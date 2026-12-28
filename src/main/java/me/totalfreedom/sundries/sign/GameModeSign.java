package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/**
 * {@code [GameMode]} with the mode on the second line, which sets the player's own game mode,
 * like {@code /gamemode <mode>}.
 */
public class GameModeSign implements SignHandler
{
    private static final String INVALID_MODE = "<red>Put survival, creative, adventure, or spectator on the second line.";

    @Override
    public String name()
    {
        return "GameMode";
    }

    @Override
    public String permission()
    {
        return "tfm.player.gamemode";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return parseMode(lines.get(0)).isPresent()
                ? Optional.empty()
                : Optional.of(INVALID_MODE);
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        return Optional.of(parseMode(lines.get(0)).map(mode ->
        {
            player.setGameMode(mode);
            // An enum name, so it's safe to put straight into MiniMessage
            return String.format("<success>Your gamemode has been set to <highlight>%s</highlight>.",
                    mode.name().toLowerCase(Locale.ROOT));
        }).orElse(INVALID_MODE));
    }

    /**
     * Takes Essentials's forms, part of the mode's name or its number, with a blank line meaning
     * survival, as well as Sundries's short forms.
     */
    private static Optional<GameMode> parseMode(String line)
    {
        final String mode = line.toLowerCase(Locale.ROOT);

        if (mode.isEmpty() || mode.equals("0") || mode.equals("s") || mode.contains("survi"))
            return Optional.of(GameMode.SURVIVAL);

        if (mode.equals("1") || mode.equals("c") || mode.contains("creat"))
            return Optional.of(GameMode.CREATIVE);

        if (mode.equals("2") || mode.equals("a") || mode.contains("advent"))
            return Optional.of(GameMode.ADVENTURE);

        if (mode.equals("3") || mode.equals("sp") || mode.contains("spec"))
            return Optional.of(GameMode.SPECTATOR);

        return Optional.empty();
    }
}
