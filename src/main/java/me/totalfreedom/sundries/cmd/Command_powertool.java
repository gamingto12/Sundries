package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "powertool", description = "Make the item you're holding run a command when you left-click. Leave the command out to remove it.",
        usage = "/powertool [command]", aliases = {"pt"})
@Permission(permission = "tfm.player.powertool", source = SourceType.ONLY_IN_GAME)
public class Command_powertool extends PowertoolCommand
{
    @Completer(value = "", position = 0, scope = Completer.Scope.ARGUMENT_TO_WORD)
    public List<String> completeCommand(CommandSender sender, String partial)
    {
        return Optional.ofNullable(server().getCommandMap().tabComplete(sender, withoutSlash(partial)))
                       .orElse(List.of());
    }

    @Callback
    public void remove(Player sender)
    {
        final Material material = sender.getInventory().getItemInMainHand().getType();

        if (!powertools().removePowertool(sender.getUniqueId(), material))
        {
            msg(sender, "<red>The item you're holding has no command. Add one with /powertool <command>.",
                    Placeholder.unparsed("command", "<command>"));
            return;
        }

        success(sender, "<success>Removed the command from <highlight><item></highlight>.",
                Placeholder.component("item", Component.translatable(material)));
    }

    @Callback
    public void bind(Player sender, @Greedy String command)
    {
        final Material material = sender.getInventory().getItemInMainHand().getType();
        final String bare = withoutSlash(command.trim());

        if (material.isAir())
        {
            msg(sender, "<red>Hold the item you want to use first.");
            return;
        }

        if (bare.isBlank())
        {
            msg(sender, "<red>That isn't a command.");
            return;
        }

        powertools().setPowertool(sender.getUniqueId(), material, bare);
        success(sender, "<success>Left-clicking with <highlight><item></highlight> now runs <highlight>/<command></highlight>.",
                Placeholder.component("item", Component.translatable(material)),
                Placeholder.unparsed("command", bare));

        if (!powertools().isEnabled(sender.getUniqueId()))
            msg(sender, "<gray>Your powertools are off. Turn them on with /powertooltoggle.");
    }

    /**
     * Drops one leading slash only, so WorldEdit's {@code //set} keeps its second.
     */
    private static String withoutSlash(String command)
    {
        return command.startsWith("/") ? command.substring(1) : command;
    }
}
