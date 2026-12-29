package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.ignore.IgnoreService;
import me.totalfreedom.sundries.teleport.TeleportRequestService;

public abstract class TeleportRequestCommand extends SundriesCommand
{
    /**
     * @return Whether to tell {@code target} about the request. False if it was refused, or if
     * {@code target} ignores {@code sender}, who is still told it was sent.
     */
    protected boolean sendRequest(Player sender, Player target, boolean here)
    {
        if (sender.equals(target))
        {
            msg(sender, "<red>You cannot send a teleport request to yourself.");
            return false;
        }

        if (!plugin().vanish().canSee(sender, target))
        {
            msg(sender, PLAYER_NOT_FOUND);
            return false;
        }

        final boolean hidden = services().require(IgnoreService.class).isHiddenFrom(target.getUniqueId(), sender);

        if (!hidden && !services().require(TeleportRequestService.class).send(sender, target, here))
        {
            msg(sender, "<red>That player has too many pending requests.");
            return false;
        }

        success(sender, "<success>Request sent to <highlight><target></highlight>.",
                playerName("target", target));
        return !hidden;
    }
}
