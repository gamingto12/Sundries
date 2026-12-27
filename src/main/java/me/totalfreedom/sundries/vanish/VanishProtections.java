package me.totalfreedom.sundries.vanish;

import java.util.EnumSet;
import java.util.Set;

import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * Keeps a vanished admin from touching the world in ways that would give them away: they pick
 * nothing up, mobs ignore them, nothing hurts them, projectiles pass through them, sculk
 * doesn't hear them, and pressure plates and tripwire don't feel them. They can still hurt others,
 * build, chat, and use blocks as normal.
 */
public class VanishProtections extends FreedomService
{
    // The void, because cancelling it would leave a vanished admin falling forever; /kill and /suicide, because they're on purpose
    private static final Set<DamageCause> LET_THROUGH = EnumSet.of(DamageCause.VOID, DamageCause.KILL, DamageCause.SUICIDE);

    private final VanishService vanish;

    public VanishProtections(FreedomPlugin plugin, VanishService vanish)
    {
        super(plugin);
        this.vanish = vanish;
    }

    @Override
    public void onStart() {}

    @Override
    public void onStop() {}

    @EventHandler(ignoreCancelled = true)
    public void onEntityPickupItem(EntityPickupItemEvent event)
    {
        if (event.getEntity() instanceof Player player && vanish.isVanished(player))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerPickupArrow(PlayerPickupArrowEvent event)
    {
        if (vanish.isVanished(event.getPlayer()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerPickupExperience(PlayerPickupExperienceEvent event)
    {
        if (vanish.isVanished(event.getPlayer()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityTarget(EntityTargetEvent event)
    {
        if (event.getTarget() instanceof Player player && vanish.isVanished(player))
            event.setCancelled(true);
    }

    /**
     * The void, /kill, and /suicide are let through, since none of them can give the admin away.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event)
    {
        if (event.getEntity() instanceof Player player
                && vanish.isVanished(player)
                && !LET_THROUGH.contains(event.getCause()))
            event.setCancelled(true);
    }

    /**
     * Cancelling makes the projectile fly through, so it doesn't stop where an unseen admin is
     * standing.
     */
    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event)
    {
        if (event.getHitEntity() instanceof Player player && vanish.isVanished(player))
            event.setCancelled(true);
    }

    /**
     * Covers every vibration a vanished admin causes, such as footsteps or breaking blocks, for
     * sculk sensors and shriekers as well as wardens and allays.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBlockReceiveGameEvent(BlockReceiveGameEvent event)
    {
        if (event.getEntity() instanceof Player player && vanish.isVanished(player))
            event.setCancelled(true);
    }

    /**
     * Pressure plates, tripwire, farmland, turtle eggs, and redstone ore ignore a vanished admin
     * walking over them, as they would a spectator.
     */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event)
    {
        if (event.getAction() == Action.PHYSICAL && vanish.isVanished(event.getPlayer()))
            event.setCancelled(true);
    }
}
