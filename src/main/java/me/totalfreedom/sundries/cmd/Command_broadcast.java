package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Greedy;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;
import me.totalfreedom.totalfreedommod.util.FUtil;

@Command(name = "broadcast", description = "Broadcasts a message to the entire server.", usage = "/broadcast <message>", aliases = {"bc", "bcast"})
@Permission(permission = "tfm.player.broadcast", source = SourceType.BOTH)
public class Command_broadcast extends SundriesCommand
{
    @Callback
    public void broadcast(CommandSender sender, @Greedy String message)
    {
        final Component formatted = MessageUtils.formatChat(message, true, true);

        if (!MessageUtils.hasVisibleText(formatted))
        {
            msg(sender, "<red>You cannot send an empty broadcast.");
            return;
        }

        FUtil.bcastMsg(MessageUtils.parse(
                "<success>[<highlight>Broadcast</highlight>] <message></success>",
                sundries().config().getMessageColors(),
                Placeholder.component("message", formatted)));
    }
}
