package me.totalfreedom.sundries.ignore;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import io.papermc.paper.event.player.AsyncChatEvent;

import reactor.core.publisher.Mono;

import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

/**
 * Who each player ignores. An ignored player is never told: whatever they send looks sent to them.
 */
public class IgnoreService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;

    private final IgnoreRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("ignores");
    // Concurrent, since chat is handled off the main thread
    private final Map<UUID, Set<UUID>> ignoredByPlayer = new ConcurrentHashMap<>();

    public IgnoreService(FreedomPlugin plugin, SundriesDatabase database)
    {
        super(plugin);
        this.repository = new IgnoreRepository(database);
    }

    @Override
    public void onStart()
    {
        try
        {
            repository.createTable();
            repository.loadIgnored().forEach((uuid, ignored) -> ignoredSet(uuid).addAll(ignored));
        }
        catch (SQLException ex)
        {
            FLog.error("Could not load who ignores whom.");
            FLog.error(ex);
        }
    }

    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        ignoredByPlayer.clear();
    }

    public Set<UUID> getIgnored(UUID uuid)
    {
        return Collections.unmodifiableSet(ignoredByPlayer.getOrDefault(uuid, Set.of()));
    }

    public void setIgnored(UUID uuid, UUID target, boolean ignored)
    {
        if (ignored)
            ignoredSet(uuid).add(target);
        else
            ignoredSet(uuid).remove(target);

        writes.enqueue(repository.setIgnored(uuid, target, ignored).onErrorResume(ex ->
        {
            FLog.error("Could not save who %s ignores: %s", uuid, ex.getMessage());
            return Mono.empty();
        }));
    }

    /**
     * Whether to hide what {@code sender} sends from {@code recipient}. Never true for an admin,
     * including one who was ignored before they became one.
     */
    public boolean isHiddenFrom(UUID recipient, CommandSender sender)
    {
        return sender instanceof Player player
                && getIgnored(recipient).contains(player.getUniqueId())
                && !plugin.ranks().isAdmin(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event)
    {
        event.viewers().removeIf(viewer -> viewer instanceof Player player
                && isHiddenFrom(player.getUniqueId(), event.getPlayer()));
    }

    private Set<UUID> ignoredSet(UUID uuid)
    {
        return ignoredByPlayer.computeIfAbsent(uuid, key -> ConcurrentHashMap.newKeySet());
    }
}
