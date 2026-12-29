package me.totalfreedom.sundries.warp;

import java.sql.SQLException;
import java.util.*;

import org.bukkit.entity.Player;
import org.bukkit.Location;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.teleport.StoredLocation;
import me.totalfreedom.sundries.teleport.TeleportService;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

import reactor.core.publisher.Mono;

public class WarpService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;

    private final MainConfig config;
    private final WarpRepository repository;
    private final TeleportService teleports;
    private final PersistenceQueue writes = new PersistenceQueue("warp");
    private final Map<String, Warp> warps = new HashMap<>();

    public WarpService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database, TeleportService teleports)
    {
        super(plugin);
        this.config = config;
        this.repository = new WarpRepository(database);
        this.teleports = teleports;
    }

    @Override
    public void onStart()
    {
        try
        {
            repository.createTable();
        }
        catch (SQLException ex)
        {
            FLog.error("Could not create the warps table, so warps won't be saved.");
            FLog.error(ex);
        }

        // putIfAbsent, because a warp set while this loads is newer than the stored row
        plugin.database().readAsync("Sundries/loadWarps", repository.loadWarps(),
                loaded -> loaded.forEach(warp -> warps.putIfAbsent(normalize(warp.name()), warp)),
                () -> {});
    }

    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        warps.clear();
    }

    public Collection<Warp> getWarps()
    {
        return List.copyOf(warps.values());
    }

    public List<String> getWarpNames()
    {
        return warps.values()
                    .stream()
                    .map(Warp::name)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
    }

    public Optional<Warp> getWarp(String name)
    {
        return Optional.ofNullable(warps.get(normalize(name)));
    }

    public List<String> getWarpNamesBy(UUID creator)
    {
        return warps.values()
                    .stream()
                    .filter(warp -> warp.creator().equals(creator))
                    .map(Warp::name)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
    }

    /**
     * Teleports {@code player} to {@code warp} and tells them how it went. {@code /warp} and
     * {@code [Warp]} signs both go through here.
     */
    public void warpTo(Player player, Warp warp)
    {
        final Optional<Location> destination = warp.location().toLocation();

        if (destination.isEmpty())
        {
            tell(player, "<red>The world that warp is in isn't available.");
            return;
        }

        teleports.teleport(player, destination.get(), false)
                 .thenAccept(teleported ->
                 {
                     if (teleported)
                         tell(player, "<success>Teleported to warp <highlight><warp></highlight>.",
                                 Placeholder.unparsed("warp", warp.name()));
                     else
                         tell(player, "<red>Could not teleport to that warp safely.");
                 });
    }

    /**
     * Saves a warp at {@code location}. Moving an existing warp keeps its original creator, so
     * an admin moving it doesn't take it over, but takes the case {@code name} was typed in.
     */
    public void setWarp(String name, UUID creator, Location location)
    {
        final String key = normalize(name);
        final UUID owner = getWarp(key).map(Warp::creator)
                                       .orElse(creator);
        final Warp warp = new Warp(name, owner, StoredLocation.of(location));

        warps.put(key, warp);
        enqueue(repository.saveWarp(warp), key);
    }

    /**
     * Stores {@code warp} unless a warp with its name already exists.
     *
     * @return Whether it was new.
     */
    public boolean importWarp(Warp warp)
    {
        final String key = normalize(warp.name());

        if (warps.putIfAbsent(key, warp) != null)
            return false;

        enqueue(repository.saveWarp(warp), key);
        return true;
    }

    public void deleteWarp(String name)
    {
        final String key = normalize(name);

        if (warps.remove(key) != null)
            enqueue(repository.deleteWarp(name), key);
    }

    private void enqueue(Mono<Void> write, String name)
    {
        writes.enqueue(write.onErrorResume(ex ->
        {
            FLog.error("Could not save a change to warp %s: %s", name, ex.getMessage());
            return Mono.empty();
        }));
    }

    private static String normalize(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }

    private void tell(Player player, String message, TagResolver... resolvers)
    {
        player.sendMessage(MiniMessage.miniMessage().deserialize(message, config.getMessageColors(), TagResolver.resolver(resolvers)));
    }
}
