package me.totalfreedom.sundries.powertool;

import java.sql.SQLException;
import java.util.*;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import reactor.core.publisher.Mono;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.api.cmd.TaggedCommandEvent;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

/**
 * Commands bound to items, run by left-clicking. A binding belongs to the player and the item type,
 * not to the item itself, so handing someone the item doesn't hand them the command.
 */
public class PowertoolService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;
    private static final String PERMISSION = "tfm.player.powertool";

    private final MainConfig config;
    private final PowertoolRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("powertools");
    private final Map<UUID, Map<Material, String>> powertools = new HashMap<>();
    private final Set<UUID> disabled = new HashSet<>();
    private final Map<UUID, Long> lastUse = new HashMap<>();
    // How often each op has used each powertool, to decide which uses /cmdspy shows
    private final Map<UUID, Map<Material, Integer>> useCounts = new HashMap<>();

    public PowertoolService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database)
    {
        super(plugin);
        this.config = config;
        this.repository = new PowertoolRepository(database);
    }

    @Override
    public void onStart()
    {
        try
        {
            repository.createTables();
            powertools.putAll(repository.loadPowertools());
            disabled.addAll(repository.loadDisabled());
        }
        catch (SQLException ex)
        {
            FLog.error("Could not load powertools.");
            FLog.error(ex);
        }
    }

    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        powertools.clear();
        disabled.clear();
        lastUse.clear();
        useCounts.clear();
    }

    /**
     * @return The player's commands by item, without their leading slash.
     */
    public Map<Material, String> getPowertools(UUID uuid)
    {
        return Collections.unmodifiableMap(powertools.getOrDefault(uuid, Map.of()));
    }

    /**
     * Binds {@code command}, without its leading slash, replacing whatever the item ran before.
     */
    public void setPowertool(UUID uuid, Material material, String command)
    {
        powertools.computeIfAbsent(uuid, key -> new EnumMap<>(Material.class))
                  .put(material, command);
        resetUseCount(uuid, material);
        save(repository.savePowertool(uuid, material, command), uuid);
    }

    /**
     * @return Whether there was a command to remove.
     */
    public boolean removePowertool(UUID uuid, Material material)
    {
        if (!getPowertools(uuid).containsKey(material))
            return false;

        powertools.get(uuid).remove(material);
        resetUseCount(uuid, material);
        save(repository.deletePowertool(uuid, material), uuid);
        return true;
    }

    public boolean isEnabled(UUID uuid)
    {
        return !disabled.contains(uuid);
    }

    public void setEnabled(UUID uuid, boolean enabled)
    {
        if (enabled)
            disabled.remove(uuid);
        else
            disabled.add(uuid);

        save(repository.setDisabled(uuid, !enabled), uuid);
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event)
    {
        // Not ignoreCancelled: a click on air counts as cancelled from the start
        if (!event.getAction().isLeftClick() || event.useItemInHand() == Event.Result.DENY)
            return;

        final Player player = event.getPlayer();
        final Material material = event.getMaterial();
        final Optional<String> command = Optional.ofNullable(getPowertools(player.getUniqueId()).get(material));

        if (command.isEmpty() || !isEnabled(player.getUniqueId()) || !plugin.ranks().hasPermission(player, PERMISSION))
            return;

        // Even during the cooldown, so clicking too fast doesn't break the block instead
        event.setCancelled(true);

        final boolean admin = plugin.ranks().isAdmin(player);

        if (!admin && !consumeUse(player.getUniqueId()))
            return;

        final boolean spied = !admin && countUse(player.getUniqueId(), material);

        // Next tick, so a command that teleports or swaps items doesn't do it in the middle of the click
        server.getScheduler().runTask(plugin, () -> run(player, command.get(), spied));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event)
    {
        lastUse.remove(event.getPlayer().getUniqueId());
        useCounts.remove(event.getPlayer().getUniqueId());
    }

    /**
     * Sends the command as if {@code player} typed it, so the mute, command blocker, text filter,
     * and spam checks all still apply. Not {@code player.chat}, which logs a second console line.
     */
    private void run(Player player, String command, boolean spied)
    {
        if (!player.isOnline())
            return;

        final String line = String.format("/%s", command);
        FLog.info("[PT] %s: %s", player.getName(), line);

        final TaggedCommandEvent event = new TaggedCommandEvent(player, line,
                config.getComponent(ConfigEntry.POWERTOOLS_SPY_TAG), spied);

        if (!event.callEvent())
            return;

        // From the event, since a listener can change the command
        if (!server.dispatchCommand(player, event.getMessage().substring(1)))
            player.sendMessage(Component.text("Unknown command. Your powertool may need changing.", NamedTextColor.RED));
    }

    private boolean consumeUse(UUID uuid)
    {
        final long now = System.currentTimeMillis();

        if (now - lastUse.getOrDefault(uuid, 0L) < config.getInteger(ConfigEntry.POWERTOOLS_OP_COOLDOWN_MILLIS))
            return false;

        lastUse.put(uuid, now);
        return true;
    }

    /**
     * Counts a use, and returns whether /cmdspy shows it: the first use of a powertool, then one
     * in every {@code powertools.op_spy_interval}.
     */
    private boolean countUse(UUID uuid, Material material)
    {
        final int uses = useCounts.computeIfAbsent(uuid, key -> new EnumMap<>(Material.class))
                                  .merge(material, 1, Integer::sum);

        return (uses - 1) % Math.max(1, config.getInteger(ConfigEntry.POWERTOOLS_OP_SPY_INTERVAL)) == 0;
    }

    private void resetUseCount(UUID uuid, Material material)
    {
        Optional.ofNullable(useCounts.get(uuid))
                .ifPresent(counts -> counts.remove(material));
    }

    private void save(Mono<Void> write, UUID uuid)
    {
        writes.enqueue(write.onErrorResume(ex ->
        {
            FLog.error("Could not save the powertools of %s: %s", uuid, ex.getMessage());
            return Mono.empty();
        }));
    }
}
