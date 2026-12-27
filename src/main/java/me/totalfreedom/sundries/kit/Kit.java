package me.totalfreedom.sundries.kit;

import java.util.List;
import java.util.UUID;

import org.bukkit.inventory.ItemStack;

/**
 * {@code items} are the kit's own copies: clone them before handing them to a player.
 */
public record Kit(String name, UUID creator, List<ItemStack> items) {}
