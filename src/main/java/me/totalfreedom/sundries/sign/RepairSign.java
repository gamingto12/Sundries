package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.util.Repair;

/**
 * {@code [Repair]} with {@code hand} or {@code all} on the second line, like {@code /repair}.
 * Essentials' cost line is ignored.
 */
public class RepairSign implements SignHandler
{
    private static final String INVALID_MODE = "<red>Put hand or all on the second line.";

    @Override
    public String name()
    {
        return "Repair";
    }

    @Override
    public String permission()
    {
        return "tfm.player.repair";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return switch (lines.get(0).toLowerCase(Locale.ROOT))
        {
            case "hand", "all" -> Optional.empty();
            default -> Optional.of(INVALID_MODE);
        };
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        return Optional.of(switch (lines.get(0).toLowerCase(Locale.ROOT))
        {
            case "hand" -> Repair.repairHand(player);
            case "all" -> Repair.repairAll(player);
            default -> INVALID_MODE;
        });
    }
}
