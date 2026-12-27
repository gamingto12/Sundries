package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.kit.Kit;
import me.totalfreedom.sundries.kit.KitPreview;

@Command(name = "showkit", description = "See what's in a kit.", usage = "/showkit <name>", aliases = {"kitpreview", "preview", "kitshow"})
@Permission(permission = "tfm.player.kit", source = SourceType.ONLY_IN_GAME)
public class Command_showkit extends KitCommand
{
    @Completer(value = "", position = 0)
    public List<String> completeKit(Player sender, String partial)
    {
        return matchingKits(partial);
    }

    @Callback
    public void showKit(Player sender, String name)
    {
        final Optional<Kit> found = kits().getKit(name);

        if (found.isEmpty())
        {
            msg(sender, "<red>No kit found with that name.");
            return;
        }

        sender.openInventory(new KitPreview(found.get().name(), kits().acceptedItems(found.get())).getInventory());
    }
}
