package me.totalfreedom.sundries.cmd;

import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.teleport.TeleportService;

@Command(name = "bottom", description = "Teleport to the lowest safe spot below you.", usage = "/bottom")
@Permission(permission = "tfm.player.bottom", source = SourceType.ONLY_IN_GAME)
public class Command_bottom extends SundriesCommand
{
    @Callback
    public void teleportToBottom(Player sender)
    {
        final Location lowest = sender.getLocation();
        lowest.setY(lowest.getWorld().getMinHeight());

        // Found here because teleport skips the safety check for creative players, which would put them in the bedrock
        final Optional<Location> landing = TeleportService.findSafeLanding(lowest);

        if (landing.isEmpty())
        {
            msg(sender, "<red>There's nowhere safe to stand below you.");
            return;
        }

        services().require(TeleportService.class)
                  .teleport(sender, landing.get(), true)
                  .thenAccept(teleported ->
                  {
                    if (teleported)
                        success(sender, "<success>Teleported to the bottom.");
                    else
                        msg(sender, "<red>Could not teleport there.");
                  });
    }
}
