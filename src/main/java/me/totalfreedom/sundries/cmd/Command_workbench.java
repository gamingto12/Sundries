package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "workbench", description = "Opens a crafting table.", usage = "/workbench", aliases = {"craft", "wb"})
@Permission(permission = "tfm.player.workbench", source = SourceType.ONLY_IN_GAME)
public class Command_workbench extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        MenuType.CRAFTING.create(sender).open();
    }
}
