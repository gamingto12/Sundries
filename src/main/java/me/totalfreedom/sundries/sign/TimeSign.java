package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bukkit.entity.Player;

/**
 * {@code [Time]} with {@code Day} or {@code Night} on the second line. Essentials changed the
 * world's time; this changes only the player's own, like {@code /ptime}.
 */
public class TimeSign implements SignHandler
{
    private static final String INVALID_TIME = "<red>Put day or night on the second line.";
    // The same ticks /ptime uses for these names
    private static final Map<String, Long> TIMES = Map.of(
            "day", 1000L,
            "night", 14000L);

    @Override
    public String name()
    {
        return "Time";
    }

    @Override
    public String permission()
    {
        return "tfm.player.ptime";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return TIMES.containsKey(lines.get(0).toLowerCase(Locale.ROOT))
                ? Optional.empty()
                : Optional.of(INVALID_TIME);
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        final String time = lines.get(0).toLowerCase(Locale.ROOT);

        return Optional.of(Optional.ofNullable(TIMES.get(time)).map(ticks ->
        {
            // Relative, as /ptime sets it, so the player's sky keeps moving from there
            player.setPlayerTime(ticks - player.getWorld().getTime(), true);
            // Only day or night get this far, so it's safe to put straight into MiniMessage
            return String.format("<success>Your client time has been set to <highlight>%s</highlight>.", time);
        }).orElse(INVALID_TIME));
    }
}
