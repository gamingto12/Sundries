package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "grindstone", description = "Opens a grindstone.", usage = "/grindstone")
@Permission(permission = "tfm.player.grindstone", source = SourceType.ONLY_IN_GAME)
public class Command_grindstone extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        MenuType.GRINDSTONE.create(sender).open();
    }
}
