package me.totalfreedom.sundries.cmd;

import java.util.Optional;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.teleport.TeleportService;

@Command(name = "jump", description = "Teleport to the block you're looking at.", usage = "/jump", aliases = {"j"})
@Permission(permission = "tfm.player.jump", source = SourceType.ONLY_IN_GAME)
public class Command_jump extends SundriesCommand
{
    private static final int BLOCKS_PER_CHUNK = 16;

    @Callback
    public void jump(Player sender)
    {
        final Optional<Block> target = targetBlock(sender);

        if (target.isEmpty())
        {
            msg(sender, "<red>You aren't looking at a block, or it's too far away.");
            return;
        }

        final Location above = target.get().getLocation().add(0, 1, 0);
        above.setRotation(sender.getYaw(), sender.getPitch());

        // Found here because teleport skips the safety check for creative players, which could put them inside a wall
        final Optional<Location> landing = TeleportService.findSafeLanding(above);

        if (landing.isEmpty())
        {
            msg(sender, "<red>There's nowhere safe to stand there.");
            return;
        }

        services().require(TeleportService.class)
                  .teleport(sender, landing.get(), true)
                  .thenAccept(teleported ->
                  {
                    if (!teleported)
                        msg(sender, "<red>Could not teleport there.");
                  });
    }

    /**
     * Looks through water, tall grass, and anything else without collision. Stops at the player's
     * view distance, because looking further would make the server load chunks.
     */
    private static Optional<Block> targetBlock(Player player)
    {
        final Location eyes = player.getEyeLocation();
        final double distance = player.getViewDistance() * BLOCKS_PER_CHUNK;

        return Optional.ofNullable(player.getWorld().rayTraceBlocks(eyes, eyes.getDirection(), distance, FluidCollisionMode.NEVER, true))
                       .map(RayTraceResult::getHitBlock);
    }
}
