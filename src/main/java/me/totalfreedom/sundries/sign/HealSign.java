package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.util.Healing;

/**
 * {@code [Heal]}, which fully heals the player, like {@code /heal}. Essentials's cost line is ignored.
 */
public class HealSign implements SignHandler
{
    @Override
    public String name()
    {
        return "Heal";
    }

    @Override
    public String permission()
    {
        return "tfm.player.heal";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return Optional.empty();
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        return Optional.of(Healing.healFully(player)
                ? "<success>You have been fully healed."
                : "<red>Could not determine maximum health.");
    }
}
