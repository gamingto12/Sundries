package me.totalfreedom.sundries.cmd;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.*;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Cooldown;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.api.cmd.SourceType;

@Command(
        name = "tps",
        description = "Shows the server's TPS and memory.",
        usage = "/tps",
        aliases = {"lagcheck", "lagsource"})
@Permission(permission = "tfm.player.tps", source = SourceType.BOTH)
public class Command_tps extends SundriesCommand
{
    /** How many entity-heavy chunks to list (admins only). */
    private static final int TOP_CHUNK_COUNT = 5;

    private static final int BLOCKS_PER_CHUNK = 16;

    /** TPS at or above this is shown green. */
    private static final double TPS_GOOD = 18.0;

    /** TPS at or above this (but below {@link #TPS_GOOD}) is shown yellow; anything lower is red. */
    private static final double TPS_WARN = 15.0;

    @Callback
    @Cooldown(5)
    public void showTps(CommandSender sender)
    {
        final double[] tps = server().getTPS();
        success(sender, "<success>TPS 1m: <tps1>, 5m: <tps2>, 15m: <tps3>",
                tpsPlaceholder("tps1", tps[0]),
                tpsPlaceholder("tps2", tps[1]),
                tpsPlaceholder("tps3", tps[2]));

        final MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        final long usedMB = heap.getUsed() / 1024 / 1024;
        final long maxMB = heap.getMax() / 1024 / 1024;
        success(sender, "<success>Memory: <highlight><used>MB</highlight> / <highlight><max>MB</highlight>",
                Placeholder.unparsed("used", String.valueOf(usedMB)),
                Placeholder.unparsed("max", String.valueOf(maxMB)));

        if (!plugin().ranks().hasPermission(sender, "tfm.admin.tps"))
            return;

        Bukkit.getWorlds().forEach(world ->
        {
            final int chunkCount = world.getLoadedChunks().length;
            final int entityCount = countNonPlayers(world.getEntities().stream());
            success(sender, "<success>World: <highlight><world></highlight> - Chunks: <highlight><chunks></highlight>, Entities: <highlight><entities></highlight>",
                    Placeholder.unparsed("world", world.getName()),
                    Placeholder.unparsed("chunks", String.valueOf(chunkCount)),
                    Placeholder.unparsed("entities", String.valueOf(entityCount)));
        });

        final List<ChunkLoad> heaviest = Bukkit.getWorlds().stream()
                .flatMap(world -> Arrays.stream(world.getLoadedChunks()))
                .map(chunk -> new ChunkLoad(chunk, countNonPlayers(Arrays.stream(chunk.getEntities()))))
                .filter(load -> load.entities() > 0)
                .sorted(Comparator.comparingInt(ChunkLoad::entities).reversed())
                .limit(TOP_CHUNK_COUNT)
                .toList();

        if (heaviest.isEmpty())
            return;

        success(sender, "<success>Top <highlight><count></highlight> Entity-Heavy Chunks:",
                Placeholder.unparsed("count", String.valueOf(heaviest.size())));
        heaviest.forEach(load -> success(sender, "<success> - <highlight><world> <x></highlight>, <highlight><z></highlight>: <highlight><entities></highlight> entities",
                Placeholder.unparsed("world", load.chunk().getWorld().getName()),
                Placeholder.unparsed("x", String.valueOf(load.chunk().getX() * BLOCKS_PER_CHUNK)),
                Placeholder.unparsed("z", String.valueOf(load.chunk().getZ() * BLOCKS_PER_CHUNK)),
                Placeholder.unparsed("entities", String.valueOf(load.entities()))));
    }

    /** A loaded chunk together with how many non-player entities it holds. */
    private record ChunkLoad(Chunk chunk, int entities) {}

    private static int countNonPlayers(Stream<? extends Entity> entities)
    {
        return (int) entities.filter(entity -> !(entity instanceof Player)).count();
    }

    /** A TPS value colored by how low it is: green when healthy, yellow when struggling, red when bad. */
    private static TagResolver tpsPlaceholder(String key, double tps)
    {
        final TextColor color = tps >= TPS_GOOD ? NamedTextColor.GREEN
                : tps >= TPS_WARN ? NamedTextColor.YELLOW
                : NamedTextColor.RED;
        return Placeholder.component(key, Component.text(formatTps(tps), color));
    }

    private static String formatTps(double tps)
    {
        return String.format(Locale.US, "%.2f", Math.min(tps, 20.0));
    }
}
