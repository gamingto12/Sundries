package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.kit.Kit;

@Command(name = "delkit", description = "Delete one of your kits.", usage = "/delkit <name>", aliases = {"remkit", "rmkit", "deletekit"})
@Permission(permission = "tfm.player.delkit", source = SourceType.ONLY_IN_GAME)
public class Command_delkit extends KitCommand
{
    private static final String OTHERS_PERMISSION = "tfm.admin.delkit.others";

    @Completer(value = "", position = 0)
    public List<String> completeKit(Player sender, String partial)
    {
        return changeableKits(sender, partial, OTHERS_PERMISSION);
    }

    @Callback
    public void deleteKit(Player sender, String name)
    {
        final Optional<Kit> found = kits().getKit(name);

        if (found.isEmpty())
        {
            msg(sender, "<red>No kit found with that name.");
            return;
        }

        if (!canChange(sender, found.get(), OTHERS_PERMISSION))
        {
            msg(sender, "<red>That kit belongs to someone else.");
            return;
        }

        kits().deleteKit(name);
        success(sender, "<success>Deleted kit <highlight><kit></highlight>.",
                Placeholder.unparsed("kit", found.get().name()));
    }
}
