package me.totalfreedom.sundries.cmd;

import java.util.Map;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "powertoollist", description = "List your powertools.", usage = "/powertoollist", aliases = {"ptlist"})
@Permission(permission = "tfm.player.powertool", source = SourceType.ONLY_IN_GAME)
public class Command_powertoollist extends PowertoolCommand
{
    @Callback
    public void list(Player sender)
    {
        final Map<Material, String> bound = powertools().getPowertools(sender.getUniqueId());

        if (bound.isEmpty())
        {
            msg(sender, "<red>You don't have any powertools.");
            return;
        }

        success(sender, "<success>Your powertools:");
        bound.forEach((material, command) -> success(sender, "<highlight><item></highlight><gray>: /<command>",
                Placeholder.component("item", Component.translatable(material)),
                Placeholder.unparsed("command", command)));
    }
}
