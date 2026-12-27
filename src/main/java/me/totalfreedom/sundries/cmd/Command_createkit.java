package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.kit.Kit;

@Command(name = "createkit", description = "Save your inventory as a kit.", usage = "/createkit <name>", aliases = {"kitcreate", "createk", "kc", "ck"})
@Permission(permission = "tfm.player.createkit", source = SourceType.ONLY_IN_GAME)
public class Command_createkit extends KitCommand
{
    // Also lifts the per-player limit
    private static final String OTHERS_PERMISSION = "tfm.admin.createkit.others";

    @Callback
    public void createKit(Player sender, String name)
    {
        if (!VALID_NAME.matcher(name).matches())
        {
            msg(sender, "<red>Kit names can only use letters, numbers, _, and -, up to 32 characters.");
            return;
        }

        final Optional<Kit> existing = kits().getKit(name);

        if (existing.isPresent() && !canChange(sender, existing.get(), OTHERS_PERMISSION))
        {
            msg(sender, "<red>That kit belongs to someone else.");
            return;
        }

        final int max = sundries().config().getInteger(ConfigEntry.KITS_MAX_PER_PLAYER);

        if (existing.isEmpty() && !plugin().ranks().hasPermission(sender, OTHERS_PERMISSION) && kits().countKitsBy(sender.getUniqueId()) >= max)
        {
            msg(sender, "<red>You've reached the limit of <max> kits. Delete one with /delkit or replace one of yours.",
                Placeholder.unparsed("max", String.valueOf(max)));
            return;
        }

        final List<ItemStack> items = kits().itemsFrom(sender);

        if (items.isEmpty())
        {
            msg(sender, "<red>Your inventory is empty.");
            return;
        }

        final Optional<ItemStack> cursed = kits().findCursed(items);

        if (cursed.isPresent())
        {
            msg(sender, "<red>Your <item> fails the item scan, so it can't go in a kit.",
                Placeholder.component("item", cursed.get().effectiveName()));
            return;
        }

        kits().createKit(name, sender.getUniqueId(), items);
        success(sender, "<success>Saved your inventory as kit <highlight><kit></highlight>.",
                Placeholder.unparsed("kit", name));
    }
}
