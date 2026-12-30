package me.totalfreedom.sundries.cmd;

import java.util.function.Consumer;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import me.totalfreedom.totalfreedommod.cmd.MessageUtils;

public abstract class ItemTextCommand extends SundriesCommand
{
    /**
     * Formats a name or lore line with & codes and MiniMessage colors and decorations. Minecraft
     * makes both italic by default, so this turns that off unless the text asks for it.
     */
    protected static Component formatItemText(String text)
    {
        return Component.empty()
                        .decoration(TextDecoration.ITALIC, false)
                        .append(MessageUtils.formatChat(text, true, true));
    }

    /**
     * Makes {@code change} to the item {@code sender} is holding. It's tried on a copy first,
     * because TFM deletes items that fail its scan, such as those with a very long name.
     *
     * @return Whether it was changed. If not, {@code sender} has been told why.
     */
    protected boolean changeHeldItem(Player sender, Consumer<ItemStack> change)
    {
        final ItemStack item = sender.getInventory().getItemInMainHand().clone();

        if (item.isEmpty())
        {
            msg(sender, "<red>You must be holding an item.");
            return false;
        }

        change.accept(item);

        return replaceHeldItem(sender, item);
    }

    /**
     * Puts {@code item} in {@code sender}'s main hand, unless TFM's item scan would delete it.
     *
     * @return Whether it was replaced. If not, {@code sender} has been told why.
     */
    protected boolean replaceHeldItem(Player sender, ItemStack item)
    {
        if (plugin().itemValidator().isCursed(item))
        {
            msg(sender, "<red>That text is too long for an item.");
            return false;
        }

        sender.getInventory().setItemInMainHand(item);
        return true;
    }
}
