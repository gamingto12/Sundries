package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

/**
 * One kind of Essentials-style sign: {@code [Name]} on the first line, with its options on the
 * three lines below.
 */
public interface SignHandler
{
    /**
     * What goes between the brackets on the first line, such as {@code Warp}.
     */
    String name();

    /**
     * The node of the command this sign stands in for. Making the sign and using it both need it,
     * so a sign never does more than its user could by command.
     */
    String permission();

    /**
     * @param lines The plain text of the three lines under the name.
     * @return Why these lines don't make a working sign, as MiniMessage, or empty if they do.
     */
    Optional<String> validate(List<String> lines);

    /**
     * @param lines The plain text of the three lines under the name.
     * @return What to tell the player, as MiniMessage, or empty if the sign already told them.
     */
    Optional<String> use(Player player, List<String> lines);
}
