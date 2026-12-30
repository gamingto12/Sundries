package me.totalfreedom.sundries.cmd;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.util.ChatFormatting;

@Command(name = "ping", description = "Pong! Shows your ping, or repeats a message back to you.", usage = "/ping [message]", aliases = {"pong", "echo"})
@Permission(permission = "tfm.player.ping", source = SourceType.BOTH)
public class Command_ping extends SundriesCommand
{
    @Callback
    public void pong(CommandSender sender)
    {
        if (sender instanceof Player player)
            success(sender, "<success>Pong! (<highlight><ping> ms</highlight>)",
                    Placeholder.unparsed("ping", String.valueOf(player.getPing())));
        else
            success(sender, "<success>Pong!");
    }

    @Callback
    public void repeat(CommandSender sender, @Greedy String message)
    {
        sender.sendMessage(ChatFormatting.format(message, !(sender instanceof Player)));
    }
}
