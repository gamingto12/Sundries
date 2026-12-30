package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.ignore.IgnoreService;
import me.totalfreedom.sundries.util.ChatFormatting;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;

@Command(name = "me", description = "Describes something you're doing in chat.", usage = "/me <action>", aliases = {"action", "describe"})
@Permission(permission = "tfm.player.me", source = SourceType.ONLY_IN_GAME)
public class Command_me extends SundriesCommand
{
    @Callback
    public void describe(Player sender, @Greedy String action)
    {
        final Component formatted = ChatFormatting.format(action, false);

        if (!MessageUtils.hasVisibleText(formatted))
        {
            msg(sender, "<red>You cannot send an empty message.");
            return;
        }

        final IgnoreService ignores = services().require(IgnoreService.class);
        final Component message = MessageUtils.parse("<success>* <highlight><player></highlight> <action>",
                sundries().config().getMessageColors(),
                Placeholder.component("player", sender.displayName()),
                Placeholder.component("action", formatted));

        server().getConsoleSender().sendMessage(message);
        server().getOnlinePlayers()
                .stream()
                .filter(viewer -> !ignores.isHiddenFrom(viewer.getUniqueId(), sender))
                .forEach(viewer -> viewer.sendMessage(message));
    }
}
