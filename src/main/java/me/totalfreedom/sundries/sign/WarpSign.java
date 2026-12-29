package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.warp.WarpService;

/**
 * {@code [Warp]} with the warp's name on the second line. Essentials's third line, a group allowed
 * to use the sign, is ignored, since TFM has no groups.
 */
public class WarpSign implements SignHandler
{
    private static final String NO_SUCH_WARP = "<red>No warp found with that name.";

    private final WarpService warps;

    public WarpSign(WarpService warps)
    {
        this.warps = warps;
    }

    @Override
    public String name()
    {
        return "Warp";
    }

    @Override
    public String permission()
    {
        return "tfm.player.warp";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return warps.getWarp(lines.get(0)).isPresent()
                ? Optional.empty()
                : Optional.of(NO_SUCH_WARP);
    }

    /**
     * The warp is looked up again, since it may have been deleted since the sign was made.
     */
    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        return warps.getWarp(lines.get(0))
                    .map(warp ->
                    {
                        warps.warpTo(player, warp);
                        return Optional.<String>empty();
                    })
                    .orElse(Optional.of(NO_SUCH_WARP));
    }
}
