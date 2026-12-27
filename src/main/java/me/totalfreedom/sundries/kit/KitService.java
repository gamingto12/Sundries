package me.totalfreedom.sundries.kit;

import java.sql.SQLException;
import java.util.*;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

import reactor.core.publisher.Mono;

public class KitService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;

    private final KitRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("kit");
    private final Map<String, Kit> kits = new HashMap<>();

    public KitService(FreedomPlugin plugin, SundriesDatabase database)
    {
        super(plugin);
        this.repository = new KitRepository(database);
    }

    @Override
    public void onStart()
    {
        try
        {
            repository.createTable();
        }
        catch (SQLException ex)
        {
            FLog.error("Could not create the kits table, so kits won't be saved.");
            FLog.error(ex);
        }

        // putIfAbsent, because a kit created while this loads is newer than the stored row
        plugin.database().readAsync("Sundries/loadKits", repository.loadKits(),
                loaded -> loaded.forEach(kit -> kits.putIfAbsent(normalize(kit.name()), kit)),
                () -> {});
    }

    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        kits.clear();
    }

    public Collection<Kit> getKits()
    {
        return List.copyOf(kits.values());
    }

    public List<String> getKitNames()
    {
        return kits.values()
                   .stream()
                   .map(Kit::name)
                   .sorted(String.CASE_INSENSITIVE_ORDER)
                   .toList();
    }

    public Optional<Kit> getKit(String name)
    {
        return Optional.ofNullable(kits.get(normalize(name)));
    }

    public long countKitsBy(UUID creator)
    {
        return kits.values()
                   .stream()
                   .filter(kit -> kit.creator().equals(creator))
                   .count();
    }

    /**
     * Every nonempty item in {@code player}'s inventory, armor and offhand included, as copies.
     */
    public List<ItemStack> itemsFrom(Player player)
    {
        return Arrays.stream(player.getInventory().getContents())
                     .filter(Objects::nonNull)
                     .filter(item -> !item.isEmpty())
                     .map(ItemStack::clone)
                     .toList();
    }

    /**
     * @return The first of {@code items} that TFM's item scan rejects.
     */
    public Optional<ItemStack> findCursed(List<ItemStack> items)
    {
        return items.stream()
                    .filter(plugin.itemValidator()::isCursed)
                    .findFirst();
    }

    /**
     * Saves {@code items} as kit {@code name}. Replacing an existing kit keeps its original
     * creator, so an admin replacing it doesn't take it over, but takes the case {@code name} was typed in.
     */
    public void createKit(String name, UUID creator, List<ItemStack> items)
    {
        final String key = normalize(name);
        final UUID owner = getKit(key).map(Kit::creator)
                                      .orElse(creator);
        final Kit kit = new Kit(name, owner, List.copyOf(items));

        kits.put(key, kit);
        enqueue(repository.saveKit(kit), key);
    }

    public void deleteKit(String name)
    {
        final String key = normalize(name);

        if (kits.remove(key) != null)
            enqueue(repository.deleteKit(name), key);
    }

    /**
     * Gives {@code player} a copy of each item in {@code kit} that TFM's item scan still accepts,
     * so a kit saved before a new scanner rule can't skip past it. What doesn't fit drops at their feet.
     *
     * @return How many items the scan rejected.
     */
    public int giveKit(Player player, Kit kit)
    {
        final ItemStack[] accepted = kit.items()
                                        .stream()
                                        .filter(item -> !plugin.itemValidator().isCursed(item))
                                        .map(ItemStack::clone)
                                        .toArray(ItemStack[]::new);

        player.getInventory()
              .addItem(accepted)
              .values()
              .forEach(overflow -> player.getWorld().dropItem(player.getLocation(), overflow));

        return kit.items().size() - accepted.length;
    }

    private void enqueue(Mono<Void> write, String name)
    {
        writes.enqueue(write.onErrorResume(ex ->
        {
            FLog.error("Could not save a change to kit %s: %s", name, ex.getMessage());
            return Mono.empty();
        }));
    }

    private static String normalize(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }
}
