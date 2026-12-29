package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.warp.Warp;

@Command(name = "warp", description = "Teleport to a warp.", usage = "/warp [name]")
@Permission(permission = "tfm.player.warp", source = SourceType.ONLY_IN_GAME)
public class Command_warp extends WarpCommand
{
    @Completer(value = "", position = 0)
    public List<String> completeWarp(Player sender, String partial)
    {
        return matchingWarps(partial);
    }

    @Callback
    public void list(Player sender)
    {
        listWarps(sender, 1);
    }

    @Callback
    public void warp(Player sender, String name)
    {
        final Optional<Warp> found = warps().getWarp(name);

        if (found.isEmpty())
        {
            msg(sender, "<red>No warp found with that name.");
            return;
        }

        warps().warpTo(sender, found.get());
    }
}
