package me.totalfreedom.sundries.cmd;

import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.api.cmd.SourceType;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Command(name = "tps", description = "Check the server's TPS and/or lag-heavy chunks", aliases = {"lagcheck", "lagsource"})
@Permission(permission = "tfm.player.tps", source = SourceType.BOTH)
public class Command_tps extends SundriesCommand
{
    @Callback
    public void showTPS(CommandSender sender)
    {
        msg(sender, "<gold><bold>Lag Diagnostics Report:</bold></gold>");

        final double[] tps = Bukkit.getServer().getTPS();
        msg(sender, "<gray>TPS:</gray> <green><tps1></green> <yellow><tps2></yellow> <red><tps3></red>",
                Placeholder.unparsed("tps1", formatTps(tps[0])),
                Placeholder.unparsed("tps2", formatTps(tps[1])),
                Placeholder.unparsed("tps3", formatTps(tps[2])));

        final MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        final long usedMB = heap.getUsed() / 1024 / 1024;
        final long maxMB = heap.getMax() / 1024 / 1024;
        msg(sender, "<gray>Memory:</gray> <yellow>" + usedMB + "MB</yellow> / <gray>" + maxMB + "MB</gray>");

        for (World world : Bukkit.getWorlds())
        {
            final int chunkCount = world.getLoadedChunks().length;
            final int entityCount = world.getEntities().size();
            msg(sender, "<aqua>World:</aqua> <green>" + world.getName() + "</green> - <yellow>Chunks:</yellow> " + chunkCount + ", <yellow>Entities:</yellow> " + entityCount);
        }

        final World overworld = Bukkit.getWorlds().getFirst();
        final List<Chunk> heavyChunks = Arrays.stream(overworld.getLoadedChunks())
                .sorted(Comparator.comparingInt(c -> -c.getEntities().length))
                .limit(5)
                .toList();

        msg(sender, "<red>Top 5 Entity-Heavy Chunks (" + overworld.getName() + "):</red>");
        for (Chunk c : heavyChunks)
        {
            msg(sender, " - <gray>" + c.getX() + ", " + c.getZ() + ":</gray> <yellow>" + c.getEntities().length + " entities</yellow>");
        }
    }

    private String formatTps(double tps)
    {
        return String.format(Locale.US, "%.2f", Math.min(tps, 20.0));
    }
}
