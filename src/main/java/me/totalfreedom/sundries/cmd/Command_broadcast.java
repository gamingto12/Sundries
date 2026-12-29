package me.totalfreedom.sundries.cmd;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Greedy;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;
import me.totalfreedom.totalfreedommod.util.FUtil;

@Command(name = "broadcast", description = "Broadcasts a message to the entire server.", usage = "/broadcast <message>", aliases = {"bc"})
@Permission(permission = "tfm.player.broadcast", source = SourceType.BOTH)
public class Command_broadcast extends SundriesCommand
{
    @Callback
    public void broadcast(@Greedy String message)
    {
        FUtil.bcastMsg(MessageUtils.parse(
                "<success>[<highlight>Broadcast</highlight>] <message></success>",
                sundries().config().getMessageColors(),
                Placeholder.component("message", MessageUtils.formatChat(message, true, false))));
    }
}