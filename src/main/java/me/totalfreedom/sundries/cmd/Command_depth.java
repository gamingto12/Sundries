package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "depth", description = "Shows how far you are above or below sea level.", usage = "/depth", aliases = {"height"})
@Permission(permission = "tfm.player.depth", source = SourceType.ONLY_IN_GAME)
public class Command_depth extends SundriesCommand
{
    @Callback
    public void showDepth(Player sender)
    {
        final int height = sender.getLocation().getBlockY() - sender.getWorld().getSeaLevel();

        if (height == 0)
        {
            success(sender, "<success>You're at sea level.");
            return;
        }

        final int blocks = Math.abs(height);

        success(sender, "<success>You're <highlight><blocks></highlight> <direction> sea level.",
                Placeholder.unparsed("blocks", String.format("%d %s", blocks, blocks == 1 ? "block" : "blocks")),
                Placeholder.unparsed("direction", height > 0 ? "above" : "below"));
    }
}
