package me.totalfreedom.sundries.cmd;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.Callback;
import me.totalfreedom.api.cmd.annotation.Command;
import me.totalfreedom.api.cmd.annotation.Permission;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;
import org.bukkit.command.CommandSender;

@Command(name = "discord", description = "Send the server's Discord invite")
@Permission(permission = "tfm.player.discord", source = SourceType.BOTH)
public class Command_discord extends SundriesCommand
{
    @Callback
    public void discord(final CommandSender sender)
    {
        success(sender,
                """
                <success>Here is the link to our Discord server:
                <highlight><discord_invite>
                <success>You must be 13 or older to join, Discord's ToS says so!
                """,
                MessageUtils.unparsed("discord_invite", getConfigEntry("DISCORD_INVITE").getString()));
    }
}
