package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.teleport.RandomTeleportService;

/**
 * {@code [RandomTeleport]}, which works like {@code /tpr}. Essentials read a named location from
 * the second line, but Sundries has one random teleport area, so the lines are ignored.
 */
public class RandomTeleportSign implements SignHandler
{
    private final RandomTeleportService randomTeleports;

    public RandomTeleportSign(RandomTeleportService randomTeleports)
    {
        this.randomTeleports = randomTeleports;
    }

    @Override
    public String name()
    {
        return "RandomTeleport";
    }

    @Override
    public String permission()
    {
        return "tfm.player.tpr";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return Optional.empty();
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        randomTeleports.teleportRandomly(player);
        return Optional.empty();
    }
}
