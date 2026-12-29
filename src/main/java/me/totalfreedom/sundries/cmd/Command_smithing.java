package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "smithing", description = "Opens a smithing table.", usage = "/smithing", aliases = {"smithingtable"})
@Permission(permission = "tfm.player.smithing", source = SourceType.ONLY_IN_GAME)
public class Command_smithing extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        MenuType.SMITHING.create(sender).open();
    }
}
