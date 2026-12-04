package me.totalfreedom.sundries.cmd;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.totalfreedommod.util.FUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.command.CommandSender;

import java.util.List;

@Command(name = "rules", description = "Show the rules/guidelines to the server")
@Permission(permission = "tfm.player.rules", source = SourceType.BOTH)
public class Command_rules extends SundriesCommand
{
    @Callback
    public void showRules(final CommandSender sender)
    {
        final List<String> RULES = sundries().config().getStringList(ConfigEntry.SERVER_RULES);
        if (RULES.isEmpty())
        {
            msg(sender, "<red>There are no configured rules. Contact the server administrator if you believe this is an error");
            return;
        }

        final Component rules = Component.join(JoinConfiguration.newlines(),RULES.stream().map(FUtil::colorizeWithLinks).toList());

        sender.sendMessage(rules);
    }
}
