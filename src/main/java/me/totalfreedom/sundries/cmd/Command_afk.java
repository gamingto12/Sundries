package me.totalfreedom.sundries.cmd;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.afk.AfkService;

@Command(name = "afk", description = "Mark yourself as away from the keyboard.", usage = "/afk [player]", aliases = {"away"})
@Permission(permission = "tfm.player.afk", source = SourceType.ONLY_IN_GAME)
public class Command_afk extends SundriesCommand
{
    private static final String OTHERS = "tfm.admin.afk.others";

    @Completer(value = "", position = 0)
    public List<String> completePlayer(CommandSender sender, String partial)
    {
        if (!plugin().ranks().hasPermission(sender, OTHERS))
            return List.of();

        return visibleNames(sender, partial);
    }

    @Callback
    @Cooldown(5)
    public void toggleSelf(Player sender)
    {
        afk().setAfk(sender, !afk().isAfk(sender));
    }

    @Callback
    @Permission(permission = OTHERS)
    public void toggleOther(Player sender, Player target)
    {
        final boolean afk = !afk().isAfk(target);
        afk().setAfk(target, afk);

        if (sender.equals(target))
            return;

        success(sender, afk
                        ? "<success>Marked <highlight><player></highlight> as AFK."
                        : "<success><highlight><player></highlight> is no longer marked AFK.",
                playerName("player", target));

        success(target, plugin().vanish().canSee(target, sender)
                        ? "<success><highlight><sender></highlight> changed your AFK status."
                        : "<success>An admin changed your AFK status.",
                playerName("sender", sender));
    }

    private AfkService afk()
    {
        return services().require(AfkService.class);
    }
}
