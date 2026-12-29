package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.api.player.IPlayerData;
import me.totalfreedom.sundries.afk.AfkService;
import me.totalfreedom.sundries.util.Durations;
import me.totalfreedom.totalfreedommod.player.Playtime;
import me.totalfreedom.totalfreedommod.player.PlaytimeService;
import me.totalfreedom.totalfreedommod.util.FUtil;

@Command(name = "whois", description = "Shows information about an online player.", usage = "/whois <player>")
@Permission(permission = "tfm.admin.whois", source = SourceType.BOTH)
public class Command_whois extends SundriesCommand
{
    @Completer(value = "", position = 0)
    public List<String> completePlayer(CommandSender sender, String partial)
    {
        return visibleNames(sender, partial);
    }

    @Callback
    public void whois(CommandSender sender, Player target)
    {
        final IPlayerData data = plugin().players().getData(target);
        final Location location = target.getLocation();
        final Playtime playtime = plugin().services()
                                          .require(PlaytimeService.class)
                                          .getPlaytime(sender, target.getUniqueId());

        success(sender, "<success>Who is <highlight><player></highlight>:",
                Placeholder.unparsed("player", target.getName()));
        success(sender, "<gray> - Nick: <highlight><nick></highlight>",
                Placeholder.component("nick", target.displayName()));
        line(sender, "UUID", target.getUniqueId().toString());
        line(sender, "Health", String.format("%.1f/20", target.getHealth()));
        line(sender, "Hunger", String.format("%d/20 (+%.1f saturation)", target.getFoodLevel(), target.getSaturation()));
        line(sender, "Exp", String.format("%d (level %d)", target.calculateTotalExperiencePoints(), target.getLevel()));
        line(sender, "Location", String.format("%s, %d, %d, %d", location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ()));
        line(sender, "Playtime", String.format("%s (%s active)",
                Durations.format(playtime.total()), Durations.format(playtime.active())));
        line(sender, "Money", String.format("%d coins", plugin().economy().getEcoPlayer(target).getWalletBalance()));
        line(sender, "IP", Optional.ofNullable(FUtil.sanitizeIp(sender, data.getIp())).orElse("unknown"));
        line(sender, "Gamemode", target.getGameMode().name().toLowerCase());
        line(sender, "God mode", yesNo(target.isInvulnerable()));
        line(sender, "OP", yesNo(target.isOp()));
        line(sender, "Fly mode", String.format("%s (%s)", yesNo(target.getAllowFlight()),
                target.isFlying() ? "flying" : "not flying"));
        line(sender, "Speed", String.valueOf(speedOf(target)));
        line(sender, "Whitelisted", yesNo(target.isWhitelisted()));
        line(sender, "Vanished", yesNo(plugin().vanish().isVanished(target)));
        line(sender, "AFK", services().require(AfkService.class)
                                      .getAfkSince(target)
                                      .map(since -> String.format("yes (for %s)", Durations.since(since)))
                                      .orElse("no"));
        line(sender, "Frozen", yesNo(data.isFrozen()));
        line(sender, "Muted", yesNo(data.isMuted()));
    }

    /**
     * The player's current speed on the scale /speed takes, from 0 to 10, where 1 is normal.
     */
    private static int speedOf(Player player)
    {
        final float normal = player.isFlying() ? 0.1F : 0.2F;
        final float speed = player.isFlying() ? player.getFlySpeed() : player.getWalkSpeed();

        return speed < normal
                ? Math.round(speed / normal)
                : Math.round(1 + (speed - normal) / (1 - normal) * 9);
    }

    private static String yesNo(boolean value)
    {
        return value ? "yes" : "no";
    }
}
