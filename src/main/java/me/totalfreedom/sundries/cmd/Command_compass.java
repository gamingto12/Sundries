package me.totalfreedom.sundries.cmd;

import java.util.List;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "compass", description = "Shows which way you're facing.", usage = "/compass", aliases = {"direction"})
@Permission(permission = "tfm.player.compass", source = SourceType.ONLY_IN_GAME)
public class Command_compass extends SundriesCommand
{
    private static final List<String> DIRECTIONS = List.of("north", "northeast", "east", "southeast",
            "south", "southwest", "west", "northwest");

    @Callback
    public void showDirection(Player sender)
    {
        // Minecraft's yaw is 0 facing south, but a compass is 0 facing north
        final int bearing = Math.floorMod(Math.round(sender.getLocation().getYaw()) + 180, 360);
        final int direction = Math.round(bearing / 45F) % DIRECTIONS.size();

        success(sender, "<success>You're facing <highlight><direction></highlight>.",
                Placeholder.unparsed("direction", DIRECTIONS.get(direction)));
    }
}
