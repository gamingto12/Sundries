package me.totalfreedom.sundries.cmd;

import java.util.Comparator;
import java.util.List;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.config.ConfigEntry;

@Command(name = "radar", description = "Shows the players near you, closest first.", usage = "/radar [radius]", aliases = {"near", "nearby"})
@Permission(permission = "tfm.player.radar", source = SourceType.ONLY_IN_GAME)
public class Command_radar extends SundriesCommand
{
    @Callback
    public void showNearby(Player sender)
    {
        showNearbyWithin(sender, maxRadius());
    }

    @Callback
    public void showNearbyWithin(Player sender, Integer limit)
    {
        final int radius = Math.clamp(limit, 1, maxRadius());
        final Location center = sender.getLocation();
        final List<Player> nearby = center.getWorld()
                                          .getPlayers()
                                          .stream()
                                          .filter(player -> !player.equals(sender))
                                          .filter(player -> distance(player, center) <= radius)
                                          .filter(player -> plugin().vanish().canSee(sender, player))
                                          .sorted(Comparator.comparingDouble(player -> distance(player, center)))
                                          .toList();

        if (nearby.isEmpty())
        {
            success(sender, "<success>There's nobody within <highlight><radius></highlight> blocks of you.",
                    Placeholder.unparsed("radius", String.valueOf(radius)));
            return;
        }

        success(sender, "<success>Players within <highlight><radius></highlight> blocks:",
                Placeholder.unparsed("radius", String.valueOf(radius)));
        nearby.forEach(player -> line(sender, player.getName(),
                String.format("%d blocks", Math.round(distance(player, center)))));
    }

    private int maxRadius()
    {
        return Math.max(1, sundries().config().getInteger(ConfigEntry.RADAR_MAX_RADIUS));
    }

    private static double distance(Player player, Location center)
    {
        return player.getLocation().distance(center);
    }
}
