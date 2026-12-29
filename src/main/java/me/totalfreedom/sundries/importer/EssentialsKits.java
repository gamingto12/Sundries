package me.totalfreedom.sundries.importer;

import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import com.earth2me.essentials.MetaItemStack;
import net.ess3.api.IEssentials;

import me.totalfreedom.sundries.kit.Kit;
import me.totalfreedom.sundries.util.FLog;

/**
 * Reads Essentials's kits with Essentials's own item parser, since its kit syntax has dozens of
 * item-specific options. Kept apart from {@link EssentialsImporter} so that only this class needs
 * Essentials's classes, and only when Essentials is loaded.
 */
final class EssentialsKits
{
    private static final Pattern SLOT_PREFIX = Pattern.compile("^slot:\\d+\\s+");

    private EssentialsKits() {}

    /**
     * Every kit with at least one item that converts and passes {@code accepted}, under its
     * Essentials name, in name order.
     */
    static List<Kit> read(Plugin essentialsPlugin, UUID creator, Predicate<ItemStack> accepted)
    {
        final IEssentials essentials = (IEssentials) essentialsPlugin;

        return essentials.getKits()
                         .getKitKeys()
                         .stream()
                         .sorted()
                         .map(name -> toKit(essentials, name, creator, accepted))
                         .flatMap(Optional::stream)
                         .toList();
    }

    private static Optional<Kit> toKit(IEssentials essentials, String name, UUID creator, Predicate<ItemStack> accepted)
    {
        final List<String> lines = kitLines(essentials, name);
        final List<ItemStack> items = lines.stream()
                                           .map(line -> parseItem(essentials, name, line))
                                           .flatMap(Optional::stream)
                                           .filter(accepted)
                                           .toList();

        if (items.size() < lines.size())
            FLog.warn("Kit %s: %d of %d lines were left out.", name, lines.size() - items.size(), lines.size());

        return items.isEmpty()
                ? Optional.empty()
                : Optional.of(new Kit(name, creator, items));
    }

    private static List<String> kitLines(IEssentials essentials, String name)
    {
        return Optional.ofNullable(essentials.getKits().getKit(name))
                       .map(kit -> kit.get("items"))
                       .filter(List.class::isInstance)
                       .map(items -> ((List<?>) items).stream()
                                                    .map(String::valueOf)
                                                    .toList())
                       .orElse(List.of());
    }

    /**
     * One kit line, the way Essentials parses it when giving the kit: an item name, an amount, then
     * options. Commands and money have no Sundries equivalent, so they're left out.
     */
    private static Optional<ItemStack> parseItem(IEssentials essentials, String kit, String line)
    {
        final String item = SLOT_PREFIX.matcher(line).replaceFirst("");

        if (item.startsWith("/") || item.startsWith("$"))
            return Optional.empty();

        try
        {
            final String[] parts = item.split(" +");
            final int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
            final MetaItemStack parsed = new MetaItemStack(essentials.getItemDb().get(parts[0], amount));

            // No sender and unsafe enchantments allowed, the same as Essentials passes for kits
            if (parts.length > 2)
                parsed.parseStringMeta(null, true, parts, 2, essentials);

            return Optional.of(parsed.getItemStack())
                           .filter(stack -> !stack.isEmpty());
        }
        catch (Exception ex)
        {
            FLog.warn("Kit %s: could not convert '%s': %s", kit, item, ex.getMessage());
            return Optional.empty();
        }
    }
}
