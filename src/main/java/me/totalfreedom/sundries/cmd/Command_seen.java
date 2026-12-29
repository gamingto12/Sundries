package me.totalfreedom.sundries.cmd;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.api.player.IPlayerData;
import me.totalfreedom.sundries.util.Durations;
import me.totalfreedom.sundries.vanish.VanishService;
import me.totalfreedom.totalfreedommod.player.Playtime;
import me.totalfreedom.totalfreedommod.player.PlaytimeService;
import me.totalfreedom.totalfreedommod.util.FUtil;

/**
 * To anyone who can't see vanished admins, one looks like they left when they vanished and, if
 * they're back, like they joined when they unvanished.
 */
@Command(name = "seen", description = "Shows when a player was last online.", usage = "/seen <player>")
@Permission(permission = "tfm.player.seen", source = SourceType.BOTH)
public class Command_seen extends SundriesCommand
{
    // Shows the UUID, IP, and ban reason, and the truth about vanished players
    private static final String DETAILS_PERMISSION = "tfm.admin.seen";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy")
                                                                          .withZone(ZoneOffset.UTC);

    @Completer(value = "", position = 0)
    public List<String> completePlayer(CommandSender sender, String partial)
    {
        return visibleNames(sender, partial);
    }

    @Callback
    public void seen(CommandSender sender, String name)
    {
        Optional.ofNullable(plugin().players().getData(name))
                .ifPresentOrElse(data -> show(sender, data),
                        () -> msg(sender, "<red>Nobody by that name has played here."));
    }

    private void show(CommandSender sender, IPlayerData data)
    {
        final boolean details = plugin().ranks().hasPermission(sender, DETAILS_PERMISSION);
        final Optional<Player> online = Optional.ofNullable(server().getPlayer(data.getUuid()))
                                                .filter(player -> details || plugin().vanish().canSee(sender, player));

        online.ifPresentOrElse(player -> showOnline(sender, player, details), () -> showOffline(sender, data, details));

        final Playtime playtime = plugin().services()
                                          .require(PlaytimeService.class)
                                          .getPlaytime(sender, data.getUuid());

        line(sender, "First joined", DATE_FORMAT.format(Instant.ofEpochSecond(data.getFirstJoinUnix())));
        line(sender, "Playtime", String.format("%s (%s active)",
                Durations.format(playtime.total()), Durations.format(playtime.active())));

        Optional.ofNullable(plugin().bans().getByUsername(data.getUsername()))
                .filter(ban -> !ban.isExpired())
                .ifPresent(ban ->
                {
                    line(sender, "Banned", "yes");

                    if (details)
                        line(sender, "Ban reason", Optional.ofNullable(ban.getReason()).orElse("none given"));
                });

        if (details)
        {
            line(sender, "UUID", data.getUuid().toString());
            line(sender, "IP", Optional.ofNullable(FUtil.sanitizeIp(sender, data.getIp())).orElse("unknown"));
        }
    }

    private void showOnline(CommandSender sender, Player player, boolean details)
    {
        final Instant since = details
                ? Instant.ofEpochMilli(player.getLastLogin())
                : vanish().getVisibleSince(player);

        success(sender, "<success><highlight><player></highlight> has been online for <highlight><time></highlight><state>.",
                Placeholder.unparsed("player", player.getName()),
                Placeholder.unparsed("time", Durations.since(since)),
                Placeholder.unparsed("state", stateOf(player)));
    }

    private void showOffline(CommandSender sender, IPlayerData data, boolean details)
    {
        final Instant since = Optional.of(data.getUsername())
                                      .filter(name -> !details)
                                      .flatMap(vanish()::getVanishedSince)
                                      .orElseGet(() -> lastSeen(data));

        success(sender, "<success><highlight><player></highlight> has been offline for <highlight><time></highlight>.",
                Placeholder.unparsed("player", data.getUsername()),
                Placeholder.unparsed("time", Durations.since(since)));
    }

    /**
     * When the player last quit, or last joined if their player file is gone.
     */
    private Instant lastSeen(IPlayerData data)
    {
        final OfflinePlayer player = server().getOfflinePlayer(data.getUuid());

        return player.getLastSeen() > 0
                ? Instant.ofEpochMilli(player.getLastSeen())
                : Instant.ofEpochSecond(data.getLastJoinUnix());
    }

    private String stateOf(Player player)
    {
        if (plugin().vanish().isVanished(player))
            return " (vanished)";

        return plugin().afk().isAfk(player) ? " (AFK)" : "";
    }

    private VanishService vanish()
    {
        return services().require(VanishService.class);
    }
}
