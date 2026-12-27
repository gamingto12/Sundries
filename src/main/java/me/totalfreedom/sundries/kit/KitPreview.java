package me.totalfreedom.sundries.kit;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.Component;

/**
 * A chest view of a kit's contents. {@link KitService} cancels every click and drag while one is
 * open, so nothing can be taken out or put in.
 */
public class KitPreview implements InventoryHolder
{
    private static final int COLUMNS = 9;

    private final Inventory inventory;

    public KitPreview(String name, List<ItemStack> items)
    {
        final int rows = Math.max(1, (items.size() + COLUMNS - 1) / COLUMNS);

        this.inventory = Bukkit.createInventory(this, rows * COLUMNS, Component.text(String.format("Kit: %s", name)));
        // setContents rather than addItem, which would merge matching stacks
        this.inventory.setContents(items.toArray(ItemStack[]::new));
    }

    @Override
    public Inventory getInventory()
    {
        return inventory;
    }
}
