package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bukkit.WeatherType;
import org.bukkit.entity.Player;

/**
 * {@code [Weather]} with {@code Sun} or {@code Storm} on the second line. Essentials changed the
 * world's weather; this changes only the player's own, like {@code /pweather}.
 */
public class WeatherSign implements SignHandler
{
    private static final String INVALID_WEATHER = "<red>Put sun or storm on the second line.";
    private static final Map<String, WeatherType> WEATHERS = Map.of(
            "sun", WeatherType.CLEAR,
            "storm", WeatherType.DOWNFALL);

    @Override
    public String name()
    {
        return "Weather";
    }

    @Override
    public String permission()
    {
        return "tfm.player.pweather";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return WEATHERS.containsKey(lines.get(0).toLowerCase(Locale.ROOT))
                ? Optional.empty()
                : Optional.of(INVALID_WEATHER);
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        final String weather = lines.get(0).toLowerCase(Locale.ROOT);

        return Optional.of(Optional.ofNullable(WEATHERS.get(weather)).map(type ->
        {
            player.setPlayerWeather(type);
            // Only sun or storm get this far, so it's safe to put straight into MiniMessage
            return String.format("<success>Your client weather has been set to <highlight>%s</highlight>.", weather);
        }).orElse(INVALID_WEATHER));
    }
}
