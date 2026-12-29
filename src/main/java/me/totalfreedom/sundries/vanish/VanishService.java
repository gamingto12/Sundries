package me.totalfreedom.sundries.vanish;

import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitTask;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;

import io.papermc.paper.event.entity.TameableDeathMessageEvent;

import net.kyori.adventure.text.Component;

import reactor.core.publisher.Mono;

import me.totalfreedom.api.vanish.IVanishService;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;
import me.totalfreedom.totalfreedommod.tablist.TabList;

/**
 * Who is vanished, and what follows from it for everyone else's client.
 * <p>
 * Vanish is stored against the lowercased name rather than the UUID, because admins join with
 * either their premium or offline UUID. It only takes effect for a player TFM counts as
 * admin, so anyone else on that name, such as an impostor, is never hidden.
 */
public class VanishService extends FreedomService implements IVanishService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;

    // Read by tf-mixins to find vanished players without depending on Sundries
    private static final String VANISHED_METADATA = "vanished";

    private final MainConfig config;
    private final VanishRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("vanish");
    // Everyone vanished, online or not, by lowercased name, to how and when they vanished
    private final Map<String, VanishState> stateByName = new HashMap<>();
    // The online players vanish currently applies to
    private final Set<UUID> vanishedOnline = new HashSet<>();
    // When each online player who has unvanished since joining did so
    private final Map<UUID, Instant> unvanishedAt = new HashMap<>();

    private Component fakeTag = Component.empty();
    private Component vanishedTag = Component.empty();
    private Component tabTag = Component.empty();
    private Component actionBar = Component.empty();
    private Component silentActionBar = Component.empty();
    private Component lostAdminMessage = Component.empty();
    private BukkitTask tickTask;

    public VanishService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database)
    {
        super(plugin);
        this.config = config;
        this.repository = new VanishRepository(database);
    }

    @Override
    public void onStart()
    {
        fakeTag = config.getComponent(ConfigEntry.VANISH_FAKE_TAG);
        vanishedTag = config.getComponent(ConfigEntry.VANISH_VANISHED_TAG);
        tabTag = config.getComponent(ConfigEntry.VANISH_TAB_TAG);
        actionBar = config.getComponent(ConfigEntry.VANISH_ACTION_BAR);
        silentActionBar = config.getComponent(ConfigEntry.VANISH_SILENT_ACTION_BAR);
        lostAdminMessage = config.getComponent(ConfigEntry.VANISH_LOST_ADMIN);

        try
        {
            repository.createTable();
            stateByName.putAll(repository.loadAll());
        }
        catch (SQLException ex)
        {
            FLog.error("Could not load vanished players, so nobody will stay vanished across a relog.");
            FLog.error(ex);
        }
        // Only matters on a reload, since stopping forgot who is vanished online
        server.getOnlinePlayers().forEach(this::restore);

        final long interval = Math.max(1, config.getInteger(ConfigEntry.VANISH_ACTION_BAR_INTERVAL_TICKS));
        tickTask = server.getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
    }

    /**
     * Leaves everyone hidden as they are, so a reload doesn't flash vanished players into view
     * before starting hides them again.
     */
    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        if (tickTask != null)
            tickTask.cancel();
        stateByName.clear();
        vanishedOnline.clear();
        unvanishedAt.clear();
    }

    @Override
    public boolean isVanished(Player player)
    {
        return vanishedOnline.contains(player.getUniqueId());
    }

    public boolean isSilent(Player player)
    {
        return isVanished(player) && Optional.ofNullable(stateByName.get(nameKey(player)))
                                             .filter(VanishState::silent)
                                             .isPresent();
    }

    /**
     * @return When {@code name} vanished, even if they're offline now, or empty if they aren't vanished.
     */
    public Optional<Instant> getVanishedSince(String name)
    {
        return Optional.ofNullable(stateByName.get(nameKey(name)))
                       .map(VanishState::since);
    }

    /**
     * @return Since when everyone could see {@code player}: when they last unvanished, or when they joined.
     */
    public Instant getVisibleSince(Player player)
    {
        return unvanishedAt.getOrDefault(player.getUniqueId(), Instant.ofEpochMilli(player.getLastLogin()));
    }

    @Override
    public boolean canSee(CommandSender viewer, Player target)
    {
        return !isVanished(target)
                || !(viewer instanceof Player player)
                || player.getUniqueId().equals(target.getUniqueId())
                || plugin.ranks().isAdmin(viewer);
    }

    @Override
    public List<Player> visiblePlayersFor(CommandSender viewer)
    {
        return server.getOnlinePlayers()
                     .stream()
                     .filter(target -> canSee(viewer, target))
                     .map(Player.class::cast)
                     .toList();
    }

    /**
     * Vanishes {@code player} and remembers it across relogs. {@code silent} is only recorded;
     * announcing anything is up to the caller.
     */
    public void vanish(Player player, boolean silent)
    {
        final VanishState state = new VanishState(silent, Instant.now());
        stateByName.put(nameKey(player), state);
        vanishedOnline.add(player.getUniqueId());
        applyVisibility(player);
        save(repository.save(nameKey(player), state), player);
        player.sendActionBar(silent ? silentActionBar : actionBar);
        refreshDisplay(player);
    }

    public void unvanish(Player player)
    {
        stateByName.remove(nameKey(player));
        vanishedOnline.remove(player.getUniqueId());
        unvanishedAt.put(player.getUniqueId(), Instant.now());
        applyVisibility(player);
        save(repository.delete(nameKey(player)), player);
        player.sendActionBar(Component.empty());
        refreshDisplay(player);
    }

    /**
     * Shows non-admins {@code player}'s quit message as if they really left, admins the same
     * tagged as fake, and Discord the real-looking one.
     */
    public void announceFakeQuit(Player player)
    {
        final Map<Boolean, List<Player>> byAdmin = onlineByAdmin();
        plugin.joinLeaveMessages().announceQuit(player, byAdmin.get(false), Component.empty(), false);
        plugin.joinLeaveMessages().announceQuit(player, byAdmin.get(true), fakeTag, true);
        plugin.joinLeaveMessages().relayQuitToDiscord(player);
    }

    /**
     * The join counterpart of {@link #announceFakeQuit}, login message included.
     */
    public void announceFakeJoin(Player player)
    {
        final Map<Boolean, List<Player>> byAdmin = onlineByAdmin();
        plugin.joinLeaveMessages().announceJoin(player, byAdmin.get(false), Component.empty(), false);
        plugin.joinLeaveMessages().announceJoin(player, byAdmin.get(true), fakeTag, true);
        plugin.joinLeaveMessages().relayJoinToDiscord(player);
    }

    @Override
    public Component tabListTag(Player player)
    {
        // Always the same tag, silent or not; only the action bar tells the admin which they are
        return isVanished(player) ? tabTag : Component.empty();
    }

    /**
     * Paper always fires the Paper subtype, which is the only one that can change the count.
     */
    @Override
    public void filterServerPing(ServerListPingEvent event)
    {
        if (vanishedOnline.isEmpty() || !(event instanceof PaperServerListPingEvent pingEvent))
            return;

        pingEvent.getListedPlayers().removeIf(listed -> vanishedOnline.contains(listed.id()));
        pingEvent.setNumPlayers(pingEvent.getNumPlayers() - vanishedOnline.size());
    }

    /**
     * LOWEST, so a relogging admin is hidden before TFM's MONITOR handlers decide whether to
     * announce them.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        final Player joined = event.getPlayer();
        restore(joined);

        vanishedOnline.stream()
                      .map(server::getPlayer)
                      .filter(Objects::nonNull)
                      .filter(vanished -> !canSee(joined, vanished))
                      .forEach(vanished -> joined.hidePlayer(plugin, vanished));
    }

    /**
     * MONITOR, so admins hear about a vanished relog after TFM's own join handlers have run.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoinAnnounce(PlayerJoinEvent event)
    {
        if (isVanished(event.getPlayer()))
            plugin.joinLeaveMessages().announceJoin(event.getPlayer(), onlineByAdmin().get(true), vanishedTag, true);
    }

    /**
     * MONITOR, and registered after TFM's services, so TFM's quit handlers still see the player
     * as vanished. Their stored row stays, which is what carries vanish across a relog.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event)
    {
        final Player player = event.getPlayer();

        if (isVanished(player))
            plugin.joinLeaveMessages().announceQuit(player, onlineByAdmin().get(true), vanishedTag, true);

        vanishedOnline.remove(player.getUniqueId());
        unvanishedAt.remove(player.getUniqueId());

        // Bukkit keeps player metadata across relogs, so it would otherwise outlive a lost admin rank
        player.removeMetadata(VANISHED_METADATA, plugin);
    }

    /**
     * Keeps a vanished admin's advancement out of public chat, and shows it to admins instead.
     */
    @EventHandler
    public void onPlayerAdvancementDone(PlayerAdvancementDoneEvent event)
    {
        Optional.ofNullable(event.message())
                .filter(message -> isVanished(event.getPlayer()))
                .ifPresent(message ->
                {
                    event.message(null);
                    tellAdmins(message);
                });
    }

    /**
     * A vanished player's own death goes only to admins. A death they caused goes as it is to
     * whoever can see them and as a plain "died" to everyone else, so the message can't name them.
     * Either way the event's message is cleared, which keeps it off Discord too.
     */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event)
    {
        final Component message = event.deathMessage();
        if (message == null)
            return;

        if (isVanished(event.getPlayer()))
        {
            event.deathMessage(null);
            tellAdmins(message);
            return;
        }

        vanishedKiller(event).ifPresent(killer ->
        {
            final Component tagged = Component.textOfChildren(vanishedTag, message);
            final Component anonymous = Component.translatable("death.attack.generic", event.getPlayer().displayName());

            event.deathMessage(null);
            server.getConsoleSender().sendMessage(tagged);
            server.getOnlinePlayers().forEach(viewer -> viewer.sendMessage(canSee(viewer, killer) ? tagged : anonymous));
        });
    }

    /**
     * Tells a pet's owner it "died" instead of naming a vanished killer they can't see.
     */
    @EventHandler
    public void onTameableDeathMessage(TameableDeathMessageEvent event)
    {
        final Tameable pet = event.getEntity();

        Optional.ofNullable(pet.getKiller())
                .filter(this::isVanished)
                .filter(killer -> !(pet.getOwner() instanceof Player owner) || !canSee(owner, killer))
                .ifPresent(killer -> event.deathMessage(Component.translatable("death.attack.generic", pet.name())));
    }

    /**
     * Applies stored vanish to a joining admin. Anyone else is shown to everyone, because Bukkit
     * remembers who hid a player across a relog, and so does the metadata across a reload. Without
     * this, someone who lost admin, or an impostor on a vanished admin's name, would stay invisible
     * to whoever was online before.
     */
    private void restore(Player player)
    {
        // The metadata survives a reload, so it still marks who was vanished if loading them failed
        final boolean wasVanished = stateByName.containsKey(nameKey(player)) || player.hasMetadata(VANISHED_METADATA);
        if (!wasVanished || !plugin.ranks().isAdmin(player))
        {
            player.removeMetadata(VANISHED_METADATA, plugin);
            updateViewers(player);
            return;
        }

        vanishedOnline.add(player.getUniqueId());
        applyVisibility(player);
        refreshDisplay(player);
    }

    /**
     * Shows or hides {@code subject} on every other online player's client, and sets whether they
     * count for sleeping, mob spawning, and collisions, and sets the {@code vanished} metadata.
     */
    private void applyVisibility(Player subject)
    {
        // Closed before the vanished flag changes, so tf-mixins counts the close the same way it counted the open
        subject.closeInventory();

        final boolean vanished = isVanished(subject);
        // AFK sets the same flag, so keep it on while either needs it
        subject.setSleepingIgnored(vanished || plugin.afk().isAfk(subject));
        subject.setAffectsSpawning(!vanished);
        subject.setCollidable(!vanished);

        if (vanished)
            subject.setMetadata(VANISHED_METADATA, new FixedMetadataValue(plugin, true));
        else
            subject.removeMetadata(VANISHED_METADATA, plugin);

        updateViewers(subject);
    }

    /**
     * Shows {@code subject} to every other online player allowed to see them, and hides them
     * from the rest.
     */
    private void updateViewers(Player subject)
    {
        server.getOnlinePlayers()
              .stream()
              .filter(viewer -> !viewer.equals(subject))
              .forEach(viewer ->
              {
                  if (canSee(viewer, subject))
                      viewer.showPlayer(plugin, subject);
                  else
                      viewer.hidePlayer(plugin, subject);
              });
    }

    /**
     * Everyone online, split into admins ({@code true}) and everyone else ({@code false}).
     */
    private Map<Boolean, List<Player>> onlineByAdmin()
    {
        return server.getOnlinePlayers()
                     .stream()
                     .map(Player.class::cast)
                     .collect(Collectors.partitioningBy(plugin.ranks()::isAdmin));
    }

    /**
     * Sends a message that was hidden from everyone else for a vanished player to admins and the
     * console only, prefixed with the vanished tag.
     */
    private void tellAdmins(Component message)
    {
        final Component tagged = Component.textOfChildren(vanishedTag, message);
        server.getConsoleSender().sendMessage(tagged);
        onlineByAdmin().get(true).forEach(admin -> admin.sendMessage(tagged));
    }

    /**
     * The vanished player a death message would name, either as what dealt the killing blow (an
     * arrow's shooter, say) or as the last player to hit the victim, as in "doommed to fall by".
     */
    private Optional<Player> vanishedKiller(PlayerDeathEvent event)
    {
        return Stream.of(event.getDamageSource().getCausingEntity(), event.getPlayer().getKiller())
                     .filter(Player.class::isInstance)
                     .map(Player.class::cast)
                     .filter(this::isVanished)
                     .findFirst();
    }

    /**
     * Redraws {@code player}'s tab list entry and nametag, which both carry the vanish tag.
     */
    private void refreshDisplay(Player player)
    {
        plugin.services().get(TabList.class).ifPresent(tabList -> tabList.refresh(player));
        plugin.ranks().updatePlayerTeam(player);
    }

    private void tick()
    {
        recheckRanks();
        sendActionBars();
    }

    private void sendActionBars()
    {
        vanishedOnline.stream()
                      .map(server::getPlayer)
                      .filter(Objects::nonNull)
                      .forEach(player -> player.sendActionBar(isSilent(player) ? silentActionBar : actionBar));
    }

    /**
     * Keeps vanish in step with ranks, which TFM changes without telling Sundries. Anyone vanished
     * who is no longer admin is unvanished, and every vanished player is shown to or hidden from
     * each viewer again, so promoting or demoting a viewer takes effect too.
     */
    private void recheckRanks()
    {
        // Collected first, since unvanishing removes from vanishedOnline
        vanishedOnline.stream()
                      .map(server::getPlayer)
                      .filter(Objects::nonNull)
                      .filter(player -> !plugin.ranks().isAdmin(player))
                      .toList()
                      .forEach(this::dropLostAdmin);

        vanishedOnline.stream()
                      .map(server::getPlayer)
                      .filter(Objects::nonNull)
                      .forEach(this::updateViewers);
    }

    /**
     * Unvanishes {@code player} after they lost admin, with a fake join unless they vanished
     * silently, since non-admins last saw them leave.
     */
    private void dropLostAdmin(Player player)
    {
        final boolean silent = isSilent(player);
        unvanish(player);
        if (!silent)
            announceFakeJoin(player);

        player.sendMessage(lostAdminMessage);
    }

    private void save(Mono<Void> write, Player player)
    {
        writes.enqueue(write.onErrorResume(ex ->
        {
            FLog.error("Could not save the vanish state of %s: %s", player.getName(), ex.getMessage());
            return Mono.empty();
        }));
    }

    private static String nameKey(Player player)
    {
        return nameKey(player.getName());
    }

    private static String nameKey(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }
}
