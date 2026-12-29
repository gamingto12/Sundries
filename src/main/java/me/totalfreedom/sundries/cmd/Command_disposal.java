package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.util.Disposal;

@Command(name = "disposal", description = "Opens a disposal. Whatever is left in it when it closes is deleted.", usage = "/disposal", aliases = {"trash"})
@Permission(permission = "tfm.player.disposal", source = SourceType.ONLY_IN_GAME)
public class Command_disposal extends SundriesCommand
{
    @Callback
    public void open(Player sender)
    {
        Disposal.open(sender);
    }
}
