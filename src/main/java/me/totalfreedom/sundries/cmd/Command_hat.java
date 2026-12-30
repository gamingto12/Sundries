package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "hat", description = "Wear the item you're holding as a hat.", usage = "/hat [remove]")
@Permission(permission = "tfm.player.hat", source = SourceType.ONLY_IN_GAME)
public class Command_hat extends SundriesCommand
{
    @Callback
    public void wear(Player sender)
    {
        final PlayerInventory inventory = sender.getInventory();
        final ItemStack held = inventory.getItemInMainHand();

        if (held.isEmpty())
        {
            msg(sender, "<red>You must be holding an item.");
            return;
        }

        // Tools and armor, the same as Essentials
        if (held.getType().getMaxDurability() > 0)
        {
            msg(sender, "<red>You can't wear that as a hat.");
            return;
        }

        final ItemStack previous = inventory.getItem(EquipmentSlot.HEAD);

        inventory.setItem(EquipmentSlot.HEAD, held);
        inventory.setItemInMainHand(previous);
        success(sender, "<success>Enjoy your new hat!");
    }

    @Callback
    @Subcommand("remove")
    public void remove(Player sender)
    {
        final PlayerInventory inventory = sender.getInventory();
        final ItemStack hat = inventory.getItem(EquipmentSlot.HEAD);

        if (hat.isEmpty())
        {
            msg(sender, "<red>You aren't wearing a hat.");
            return;
        }

        if (inventory.firstEmpty() == -1)
        {
            msg(sender, "<red>Your inventory is full.");
            return;
        }

        inventory.setItem(EquipmentSlot.HEAD, ItemStack.empty());
        inventory.addItem(hat);
        success(sender, "<success>Your hat has been removed.");
    }
}
