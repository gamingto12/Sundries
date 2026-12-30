package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "more", description = "Fills the item stack in hand to specified amount, or to maximum size if none is specified.", usage = "/more")
@Permission(permission = "tfm.player.more", source = SourceType.ONLY_IN_GAME)
public class Command_more extends SundriesCommand
{
    private static final int STACK_SIZE = 64;

    @Callback
    public void more(Player sender)
    {
        final ItemStack item = sender.getInventory().getItemInMainHand();

        if (item.isEmpty())
        {
            msg(sender, "<red>You must be holding an item.");
            return;
        }

        if (item.getAmount() >= STACK_SIZE)
        {
            msg(sender, "<red>You are already holding a full stack.");
            return;
        }

        item.setAmount(STACK_SIZE);
        sender.getInventory().setItemInMainHand(item);
    }
}