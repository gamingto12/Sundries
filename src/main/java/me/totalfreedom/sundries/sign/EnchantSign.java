package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

/**
 * {@code [Enchant]} with an item, or {@code *} for any, on the second line and
 * {@code enchantment:level} on the third, which enchants the held item. It follows TFM's
 * {@code /enchant add}: the enchantment has to fit the item, and the level is kept between 1 and
 * the enchantment's highest. As on Essentials' signs, no level means the highest and 0 removes it.
 */
public class EnchantSign implements SignHandler
{
    private static final String INVALID_ITEM = "<red>Put an item, or * for any item, on the second line.";
    private static final String INVALID_ENCHANTMENT = "<red>Put an enchantment and level, such as sharpness:5, on the third line.";

    @Override
    public String name()
    {
        return "Enchant";
    }

    @Override
    public String permission()
    {
        return "tfm.player.enchant";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        if (!isAnyItem(lines.get(0)) && Material.matchMaterial(lines.get(0)) == null)
            return Optional.of(INVALID_ITEM);

        return parseEnchantment(lines.get(1)).isPresent()
                ? Optional.empty()
                : Optional.of(INVALID_ENCHANTMENT);
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        final ItemStack held = player.getInventory().getItemInMainHand();
        final Optional<EnchantmentLine> parsed = parseEnchantment(lines.get(1));

        if (parsed.isEmpty())
            return Optional.of(INVALID_ENCHANTMENT);

        if (held.isEmpty() || !matchesItem(lines.get(0), held))
            return Optional.of("<red>Hold the item this sign enchants.");

        final Enchantment enchantment = parsed.get().enchantment();

        if (parsed.get().level() == 0)
        {
            held.removeEnchantment(enchantment);
            return Optional.of("<success>Removed that enchantment from the item you're holding.");
        }

        if (!enchantment.canEnchantItem(held))
            return Optional.of("<red>This enchantment can't be applied to the item you're holding.");

        held.addEnchantment(enchantment, Math.clamp(parsed.get().level(), 1, enchantment.getMaxLevel()));
        return Optional.of("<success>Enchanted the item you're holding.");
    }

    private static boolean isAnyItem(String line)
    {
        return line.equals("*") || line.equalsIgnoreCase("any");
    }

    private static boolean matchesItem(String line, ItemStack held)
    {
        return isAnyItem(line) || held.getType() == Material.matchMaterial(line);
    }

    /**
     * {@code name:level}, or just {@code name} for the highest level. Names are Minecraft's, such
     * as {@code sharpness}.
     */
    private static Optional<EnchantmentLine> parseEnchantment(String line)
    {
        final String[] parts = line.toLowerCase(Locale.ROOT).split(":", 2);
        final Optional<Enchantment> enchantment = Optional.ofNullable(NamespacedKey.fromString(parts[0]))
                                                          .map(key -> RegistryAccess.registryAccess()
                                                                                    .getRegistry(RegistryKey.ENCHANTMENT)
                                                                                    .get(key));

        if (enchantment.isEmpty())
            return Optional.empty();

        if (parts.length == 1)
            return Optional.of(new EnchantmentLine(enchantment.get(), enchantment.get().getMaxLevel()));

        try
        {
            final int level = Integer.parseInt(parts[1]);
            return level < 0
                    ? Optional.empty()
                    : Optional.of(new EnchantmentLine(enchantment.get(), level));
        }
        catch (NumberFormatException ex)
        {
            return Optional.empty();
        }
    }

    private record EnchantmentLine(Enchantment enchantment, int level) {}
}
