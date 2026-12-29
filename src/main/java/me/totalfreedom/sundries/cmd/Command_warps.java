package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "warps", description = "List the warps.", usage = "/warps [page]")
@Permission(permission = "tfm.player.warp", source = SourceType.ONLY_IN_GAME)
public class Command_warps extends WarpCommand
{
    @Callback
    public void firstPage(Player sender)
    {
        listWarps(sender, 1);
    }

    @Callback
    public void page(Player sender, int page)
    {
        listWarps(sender, page);
    }
}
