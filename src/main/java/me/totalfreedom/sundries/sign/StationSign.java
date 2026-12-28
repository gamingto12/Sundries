package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

/**
 * A sign with no options that opens a menu, such as {@code [Anvil]}, the same as its command.
 */
public class StationSign implements SignHandler
{
    private final String name;
    private final String permission;
    private final Consumer<Player> open;

    public StationSign(String name, String permission, Consumer<Player> open)
    {
        this.name = name;
        this.permission = permission;
        this.open = open;
    }

    @Override
    public String name()
    {
        return name;
    }

    @Override
    public String permission()
    {
        return permission;
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return Optional.empty();
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        open.accept(player);
        return Optional.empty();
    }
}
