package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "rules", description = "Shows the server rules.", usage = "/rules")
@Permission(permission = "tfm.server.info", source = SourceType.BOTH)
public class Command_rules extends InfoCommand
{
    @Callback
    public void show(CommandSender sender)
    {
        showPage(sender, "rules");
    }
}
