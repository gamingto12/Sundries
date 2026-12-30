package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "more", description = "Fills the item stack in hand to specified amount, or to maximum size if none is specified.", usage = "/more [amount]")
@Permission(permission = "tfm.player.more", source = SourceType.ONLY_IN_GAME)
public class Command_more extends SundriesCommand
{
    private static final int MAX_STACK_SIZE = 64;

    @Callback
    public void more(Player sender)
    {
        addItems(sender, MAX_STACK_SIZE);
    }

    @Callback
    public void more(Player sender, String input)
    {
        final int amount;

        try
        {
            amount = Integer.parseInt(input);
        }
        catch (NumberFormatException ex)
        {
            msg(sender, "<red>That is not a valid number.");
            return;
        }

        if (amount < 1 || amount > MAX_STACK_SIZE)
        {
            msg(sender, "<red>Pick an amount between 1 and <max>.",
                    Placeholder.unparsed("max", String.valueOf(MAX_STACK_SIZE)));
            return;
        }

        addItems(sender, amount);
    }

    private void addItems(Player sender, int amount)
    {
        final ItemStack item = sender.getInventory().getItemInMainHand();

        if (item.isEmpty())
        {
            msg(sender, "<red>You must be holding an item.");
            return;
        }

        if (item.getAmount() >= MAX_STACK_SIZE)
        {
            msg(sender, "<red>You are already holding a full stack.");
            return;
        }

        item.setAmount(Math.min(item.getAmount() + amount, MAX_STACK_SIZE));
        sender.getInventory().setItemInMainHand(item);
    }
}