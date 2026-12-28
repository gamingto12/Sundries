package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

/**
 * {@code [Loom]}, which opens a loom, like {@code /loom}.
 */
public class LoomSign implements SignHandler
{
    @Override
    public String name()
    {
        return "Loom";
    }

    @Override
    public String permission()
    {
        return "tfm.player.loom";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return Optional.empty();
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        MenuType.LOOM.create(player).open();
        return Optional.empty();
    }
}
