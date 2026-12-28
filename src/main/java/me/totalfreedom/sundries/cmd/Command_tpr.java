package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.teleport.RandomTeleportService;

@Command(name = "tpr", description = "Teleport to a random location.", usage = "/tpr", aliases = {"tprandom", "rtp"})
@Permission(permission = "tfm.player.tpr", source = SourceType.ONLY_IN_GAME)
public class Command_tpr extends SundriesCommand
{
    @Callback
    public void teleportRandomly(Player sender)
    {
        services().require(RandomTeleportService.class).teleportRandomly(sender);
    }
}
