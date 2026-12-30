package me.totalfreedom.sundries.cmd;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "itemlore", description = "Edit the lore of the item you're holding.", usage = "/itemlore <add <text> | set <line> <text> | clear>", aliases = {"lore", "ilore"})
@Permission(permission = "tfm.player.itemlore", source = SourceType.ONLY_IN_GAME)
public class Command_itemlore extends ItemTextCommand
{
    // TFM's item scan deletes items with more lines than this
    private static final int MAX_LINES = 24;

    @Callback
    @Subcommand("add")
    public void add(Player sender, @Greedy String text)
    {
        final List<Component> lines = heldLore(sender);

        if (lines.size() >= MAX_LINES)
        {
            msg(sender, "<red>An item can't have more than <max> lines of lore.",
                    Placeholder.unparsed("max", String.valueOf(MAX_LINES)));
            return;
        }

        final Component formatted = formatItemText(text);

        lines.add(formatted);

        if (setHeldLore(sender, lines))
            success(sender, "<success>You have added <highlight><text></highlight> to your held item's lore.",
                    Placeholder.component("text", formatted));
    }

    @Callback
    @Subcommand("set")
    public void set(Player sender, int line, @Greedy String text)
    {
        final List<Component> lines = heldLore(sender);

        if (line < 1 || line > lines.size())
        {
            msg(sender, "<red>Your held item doesn't have lore on line <line>.",
                    Placeholder.unparsed("line", String.valueOf(line)));
            return;
        }

        final Component formatted = formatItemText(text);

        lines.set(line - 1, formatted);

        if (setHeldLore(sender, lines))
            success(sender, "<success>You have set line <highlight><line></highlight> of your held item's lore to <highlight><text></highlight>.",
                    Placeholder.unparsed("line", String.valueOf(line)),
                    Placeholder.component("text", formatted));
    }

    @Callback
    @Subcommand("clear")
    public void clear(Player sender)
    {
        if (changeHeldItem(sender, item -> item.resetData(DataComponentTypes.LORE)))
            success(sender, "<success>You have cleared this item's lore.");
    }

    private boolean setHeldLore(Player sender, List<Component> lines)
    {
        return changeHeldItem(sender, item -> item.setData(DataComponentTypes.LORE, ItemLore.lore(lines)));
    }

    /**
     * A copy of the held item's lore that can be changed. Empty if it has none.
     */
    private static List<Component> heldLore(Player player)
    {
        return Optional.ofNullable(player.getInventory().getItemInMainHand().getData(DataComponentTypes.LORE))
                       .map(ItemLore::lines)
                       .map(ArrayList::new)
                       .orElseGet(ArrayList::new);
    }
}
