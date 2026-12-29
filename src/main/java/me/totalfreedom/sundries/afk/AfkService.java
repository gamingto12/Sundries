package me.totalfreedom.sundries.afk;

import java.time.Instant;
import java.util.*;

import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.*;
import org.bukkit.scheduler.BukkitTask;

import io.papermc.paper.event.player.AsyncChatEvent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.afk.IAfkService;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.tablist.TabList;

/**
 * Who is AFK. Players go AFK with /afk, or after {@code afk.auto_seconds} without moving,
 * interacting, chatting, fishing, or running a command, and come back on any of those. Nothing
 * is saved, so everyone starts out active after a restart.
 */
public class AfkService extends FreedomService implements IAfkService
{
    private static final long CHECK_INTERVAL_TICKS = 20L;

    private final MainConfig config;
    // Who is AFK, and since when
    private final Map<UUID, Instant> afkPlayers = new HashMap<>();
    private final Map<UUID, Instant> lastActive = new HashMap<>();
    private Optional<BukkitTask> idleCheck = Optional.empty();

    public AfkService(FreedomPlugin plugin, MainConfig config)
    {
        super(plugin);
        this.config = config;
    }

    @Override
    public void onStart()
    {
        // Players already online after a /sundries reload start the clock now
        final Instant now = Instant.now();
        server.getOnlinePlayers().forEach(player -> lastActive.put(player.getUniqueId(), now));

        idleCheck = Optional.of(server.getScheduler().runTaskTimer(plugin, this::markIdlePlayers,
                CHECK_INTERVAL_TICKS, CHECK_INTERVAL_TICKS));
    }

    @Override
    public void onStop()
    {
        idleCheck.ifPresent(BukkitTask::cancel);
        idleCheck = Optional.empty();

        // Cleared quietly, so a reload doesn't announce everyone coming back
        final List<Player> wereAfk = afkPlayers.keySet()
                                               .stream()
                                               .map(server::getPlayer)
                                               .filter(Objects::nonNull)
                                               .toList();
        afkPlayers.clear();
        lastActive.clear();
        wereAfk.forEach(this::apply);
    }

    @Override
    public boolean isAfk(Player player)
    {
        return afkPlayers.containsKey(player.getUniqueId());
    }

    /**
     * @return When {@code player} went AFK, or empty if they aren't.
     */
    public Optional<Instant> getAfkSince(Player player)
    {
        return Optional.ofNullable(afkPlayers.get(player.getUniqueId()));
    }

    /**
     * Sets {@code player}'s AFK state and announces it, unless it's already that. A vanished
     * player is told privately instead, so the announcement can't give them away.
     */
    public void setAfk(Player player, boolean afk)
    {
        if (isAfk(player) == afk)
            return;

        if (afk)
            afkPlayers.put(player.getUniqueId(), Instant.now());
        else
        {
            afkPlayers.remove(player.getUniqueId());
            lastActive.put(player.getUniqueId(), Instant.now());
        }

        apply(player);
        announce(player, afk ? ConfigEntry.AFK_NOW_AFK : ConfigEntry.AFK_NO_LONGER_AFK);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        lastActive.put(event.getPlayer().getUniqueId(), Instant.now());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event)
    {
        afkPlayers.remove(event.getPlayer().getUniqueId());
        lastActive.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event)
    {
        // Only walking counts, not turning the head
        if (event.hasChangedPosition())
            markActive(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerInteract(PlayerInteractEvent event)
    {
        markActive(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerFish(PlayerFishEvent event)
    {
        markActive(event.getPlayer());
    }

    /**
     * Counts even a cancelled message, such as a muted player's, since they're clearly at the keyboard.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onAsyncChat(AsyncChatEvent event)
    {
        // Chat arrives off the main thread
        final Player player = event.getPlayer();

        server.getScheduler().runTask(plugin, () ->
        {
            if (player.isOnline())
                markActive(player);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event)
    {
        // /afk decides for itself, or typing it while AFK would end AFK and then start it again
        if (!isAfkCommand(event.getMessage()))
            markActive(event.getPlayer());
    }

    private void markActive(Player player)
    {
        lastActive.put(player.getUniqueId(), Instant.now());
        setAfk(player, false);
    }

    private void markIdlePlayers()
    {
        final int seconds = config.getInteger(ConfigEntry.AFK_AUTO_SECONDS);

        if (seconds <= 0)
            return;

        final Instant now = Instant.now();
        final Instant cutoff = now.minusSeconds(seconds);

        server.getOnlinePlayers()
              .stream()
              .filter(player -> !isAfk(player))
              .filter(player -> lastActive.getOrDefault(player.getUniqueId(), now).isBefore(cutoff))
              .forEach(player -> setAfk(player, true));
    }

    /**
     * Brings the sleep flag and the tab list in line with the AFK state. Vanish sets the same
     * sleep flag, so each one keeps it on while the other needs it.
     */
    private void apply(Player player)
    {
        player.setSleepingIgnored(isAfk(player) || plugin.vanish().isVanished(player));
        plugin.services().get(TabList.class).ifPresent(tabList -> tabList.refresh(player));
    }

    private void announce(Player player, ConfigEntry entry)
    {
        final Component message = MiniMessage.miniMessage().deserialize(config.getString(entry),
                config.getMessageColors(), Placeholder.component("player", player.displayName()));

        if (!plugin.vanish().isVanished(player))
        {
            server.broadcast(message);
            return;
        }

        // Only those who can see a vanished player hear about it, tagged like vanish's own notices
        final Component tagged = Component.textOfChildren(config.getComponent(ConfigEntry.VANISH_VANISHED_TAG), message);

        server.getConsoleSender().sendMessage(tagged);
        server.getOnlinePlayers()
              .stream()
              .filter(viewer -> plugin.vanish().canSee(viewer, player))
              .forEach(viewer -> viewer.sendMessage(tagged));
    }

    /**
     * Matches /afk by the command's real name, so its aliases count too.
     */
    private boolean isAfkCommand(String message)
    {
        final String label = message.substring(1).split(" ", 2)[0];

        return Optional.ofNullable(server.getCommandMap().getCommand(label))
                       .map(Command::getName)
                       .filter("afk"::equalsIgnoreCase)
                       .isPresent();
    }
}
