package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "kits", description = "List the kits.", usage = "/kits [page]")
@Permission(permission = "tfm.player.kit", source = SourceType.ONLY_IN_GAME)
public class Command_kits extends KitCommand
{
    @Callback
    public void firstPage(Player sender)
    {
        listKits(sender, 1);
    }

    @Callback
    public void page(Player sender, int page)
    {
        listKits(sender, page);
    }
}
