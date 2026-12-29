package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "powertooltoggle", description = "Turn all your powertools on or off.", usage = "/powertooltoggle", aliases = {"ptt", "pttoggle"})
@Permission(permission = "tfm.player.powertool", source = SourceType.ONLY_IN_GAME)
public class Command_powertooltoggle extends PowertoolCommand
{
    @Callback
    public void toggle(Player sender)
    {
        final boolean enabled = !powertools().isEnabled(sender.getUniqueId());
        powertools().setEnabled(sender.getUniqueId(), enabled);

        success(sender, "<success>Powertools <highlight><state></highlight>.",
                Placeholder.unparsed("state", enabled ? "enabled" : "disabled"));
    }
}
