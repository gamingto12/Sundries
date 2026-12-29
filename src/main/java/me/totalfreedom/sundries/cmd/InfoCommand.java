package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;

import me.totalfreedom.sundries.info.InfoService;

public abstract class InfoCommand extends SundriesCommand
{
    protected final InfoService info()
    {
        return services().require(InfoService.class);
    }

    protected void showPage(CommandSender sender, String name)
    {
        info().getPage(name)
              .ifPresentOrElse(sender::sendMessage, () -> msg(sender, "<red>There's no page by that name."));
    }
}
