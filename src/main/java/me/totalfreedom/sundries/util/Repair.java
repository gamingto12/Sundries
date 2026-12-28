package me.totalfreedom.sundries.util;

import java.util.Arrays;
import java.util.Objects;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/**
 * The repairs behind {@code /repair} and {@code [Repair]} signs. Each returns what to tell the
 * player, as MiniMessage.
 */
public final class Repair
{
    private Repair() {}

    public static String repairHand(Player player)
    {
        return repair(player.getInventory().getItemInMainHand())
                ? "<success>Repaired the item you're holding."
                : "<red>The item you're holding doesn't need repairing.";
    }

    /**
     * Everything {@code player} is carrying, armor and offhand included.
     */
    public static String repairAll(Player player)
    {
        // repair fixes the item and reports whether it needed it, so this counts the fixed ones
        final long repaired = Arrays.stream(player.getInventory().getContents())
                                    .filter(Objects::nonNull)
                                    .filter(Repair::repair)
                                    .count();

        return repaired == 0
                ? "<red>Nothing you're carrying needs repairing."
                : String.format("<success>Repaired <highlight>%d</highlight> item(s).", repaired);
    }

    /**
     * @return Whether {@code item} was damaged, and so was repaired.
     */
    private static boolean repair(ItemStack item)
    {
        if (!(item.getItemMeta() instanceof Damageable damageable) || !damageable.hasDamage())
            return false;

        damageable.setDamage(0);
        item.setItemMeta(damageable);
        return true;
    }
}
