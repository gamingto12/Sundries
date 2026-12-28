package me.totalfreedom.sundries.util;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/**
 * The full heal behind {@code /heal} and {@code [Heal]} signs.
 */
public final class Healing
{
    private Healing() {}

    /**
     * Restores {@code player}'s health, hunger, and saturation, puts out any fire, and clears
     * their potion effects.
     *
     * @return False if their maximum health couldn't be read, in which case nothing changed.
     */
    public static boolean healFully(Player player)
    {
        final AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);

        if (maxHealth == null)
            return false;

        player.setHealth(maxHealth.getValue());
        player.setFoodLevel(20);
        player.setSaturation(20.0F);
        player.setFireTicks(0);
        player.clearActivePotionEffects();
        return true;
    }
}
