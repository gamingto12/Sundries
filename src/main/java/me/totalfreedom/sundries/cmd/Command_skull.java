package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.skull.SkullService;
import me.totalfreedom.sundries.skull.SkullService.Skin;
import me.totalfreedom.sundries.util.FLog;

@Command(name = "skull", description = "Get a player's skull.", usage = "/skull [player]", aliases = {"head"})
@Permission(permission = "tfm.player.skull", source = SourceType.ONLY_IN_GAME)
public class Command_skull extends SundriesCommand
{
    @Completer(value = "", position = 0)
    public List<String> completeUsername(Player sender, String partial)
    {
        return visibleNames(sender, partial);
    }

    @Callback
    public void skullSelf(Player sender)
    {
        skull(sender, sender.getName());
    }

    @Cooldown(3)
    @Callback
    public void skull(Player sender, String name)
    {
        if (!SkullService.isValidUsername(name))
        {
            msg(sender, "<red>That is not a valid Minecraft username.");
            return;
        }

        final SkullService skulls = services().require(SkullService.class);

        skulls.fetchSkin(name).whenCompleteAsync((skin, throwable) ->
        {
            if (!sender.isOnline())
                return;

            if (throwable != null)
            {
                FLog.error("Could not fetch the skin of %s: %s", name, throwable);
                msg(sender, "<red>There was an error querying Minecraft Services.");
                return;
            }

            giveSkull(sender, skulls, name, skin);
        }, server().getScheduler().getMainThreadExecutor(sundries()));
    }

    private void giveSkull(Player sender, SkullService skulls, String name, Optional<Skin> skin)
    {
        final ItemStack skull = skin.map(skulls::createSkull).orElseGet(() -> skulls.createDefaultSkull(name));

        if (!sender.getInventory().addItem(skull).isEmpty())
        {
            msg(sender, "<red>Your inventory is full.");
            return;
        }

        success(sender, "<success>You have been given <highlight><name></highlight>'s skull.",
                Placeholder.unparsed("name", skin.map(Skin::name).orElse(name)));
    }
}