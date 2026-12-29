package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "anvil", description = "Opens an anvil.", usage = "/anvil")
@Permission(permission = "tfm.player.anvil", source = SourceType.ONLY_IN_GAME)
public class Command_anvil extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        MenuType.ANVIL.create(sender).open();
    }
}
