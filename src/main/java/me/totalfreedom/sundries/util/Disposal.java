package me.totalfreedom.sundries.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

/**
 * The inventory behind {@code /disposal} and {@code [Disposal]} signs. Nothing keeps it once it
 * closes, so whatever is left in it is deleted.
 */
public final class Disposal
{
    private static final int SIZE = 36;

    private Disposal() {}

    public static void open(Player player)
    {
        player.openInventory(Bukkit.createInventory(null, SIZE, Component.text("Disposal")));
    }
}
