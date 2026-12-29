package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "vote", description = "Shows where to vote for the server.", usage = "/vote")
@Permission(permission = "tfm.server.info", source = SourceType.BOTH)
public class Command_vote extends InfoCommand
{
    @Callback
    public void show(CommandSender sender)
    {
        showPage(sender, "vote");
    }
}
