package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import io.papermc.paper.datacomponent.DataComponentTypes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.totalfreedommod.cmd.MessageUtils;

@Command(name = "itemname", description = "Name the item you're holding, or clear its name.", usage = "/itemname [name]", aliases = {"iname", "itemrename", "irename"})
@Permission(permission = "tfm.player.itemname", source = SourceType.ONLY_IN_GAME)
public class Command_itemname extends ItemTextCommand
{
    @Callback
    public void clear(Player sender)
    {
        if (changeHeldItem(sender, item -> item.resetData(DataComponentTypes.CUSTOM_NAME)))
            success(sender, "<success>You have cleared this item's name.");
    }

    @Callback
    public void rename(Player sender, @Greedy String name)
    {
        final Component formatted = formatItemText(name);

        if (!MessageUtils.hasVisibleText(formatted))
        {
            msg(sender, "<red>That name has no text in it.");
            return;
        }

        if (changeHeldItem(sender, item -> item.setData(DataComponentTypes.CUSTOM_NAME, formatted)))
            success(sender, "<success>You have renamed your held item to <highlight><name></highlight>.",
                    Placeholder.component("name", formatted));
    }
}
