package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "cartography", description = "Opens a cartography table.", usage = "/cartography", aliases = {"cartographytable"})
@Permission(permission = "tfm.player.cartography", source = SourceType.ONLY_IN_GAME)
public class Command_cartography extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        MenuType.CARTOGRAPHY_TABLE.create(sender).open();
    }
}
