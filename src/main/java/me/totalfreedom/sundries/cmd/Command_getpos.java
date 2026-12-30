package me.totalfreedom.sundries.cmd;

import java.util.List;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "getpos", description = "Shows your coordinates.", usage = "/getpos [player]", aliases = {"coords", "position", "whereami"})
@Permission(permission = "tfm.player.getpos", source = SourceType.BOTH)
public class Command_getpos extends SundriesCommand
{
    private static final String OTHERS = "tfm.admin.getpos.others";

    @Completer(value = "", position = 0)
    public List<String> completePlayer(CommandSender sender, String partial)
    {
        if (!plugin().ranks().hasPermission(sender, OTHERS))
            return List.of();

        return visibleNames(sender, partial);
    }

    @Callback
    public void showOwn(Player sender)
    {
        show(sender, sender);
    }

    @Callback
    @Permission(permission = OTHERS)
    public void show(CommandSender sender, Player target)
    {
        final Location location = target.getLocation();

        success(sender, sender.equals(target)
                        ? "<success>Your position:"
                        : "<success>Position of <highlight><player></highlight>:",
                playerName("player", target));
        line(sender, "World", location.getWorld().getName());
        line(sender, "X", String.format("%.2f", location.getX()));
        line(sender, "Y", String.format("%.2f", location.getY()));
        line(sender, "Z", String.format("%.2f", location.getZ()));
        line(sender, "Yaw", String.format("%.1f", location.getYaw()));
        line(sender, "Pitch", String.format("%.1f", location.getPitch()));
    }
}
