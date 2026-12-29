package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.kit.KitService;

/**
 * {@code [Kit]} with the kit's name on the second line. Essentials's third line, a group allowed to
 * use the sign, is ignored, since TFM has no groups.
 */
public class KitSign implements SignHandler
{
    private static final String NO_SUCH_KIT = "<red>No kit found with that name.";

    private final KitService kits;

    public KitSign(KitService kits)
    {
        this.kits = kits;
    }

    @Override
    public String name()
    {
        return "Kit";
    }

    @Override
    public String permission()
    {
        return "tfm.player.kit";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return kits.getKit(lines.get(0)).isPresent()
                ? Optional.empty()
                : Optional.of(NO_SUCH_KIT);
    }

    /**
     * The kit is looked up again, since it may have been deleted since the sign was made.
     */
    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        return kits.getKit(lines.get(0))
                   .map(kit ->
                   {
                       kits.receiveKit(player, kit);
                       return Optional.<String>empty();
                   })
                   .orElse(Optional.of(NO_SUCH_KIT));
    }
}
