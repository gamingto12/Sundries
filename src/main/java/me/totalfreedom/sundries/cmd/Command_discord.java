package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "discord", description = "Shows the link to our Discord.", usage = "/discord")
@Permission(permission = "tfm.server.info", source = SourceType.BOTH)
public class Command_discord extends InfoCommand
{
    @Callback
    public void show(CommandSender sender)
    {
        showPage(sender, "discord");
    }
}
