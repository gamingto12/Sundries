package me.totalfreedom.sundries.kit;

import java.sql.SQLException;
import java.util.*;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

import reactor.core.publisher.Mono;

public class KitService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;

    private final MainConfig config;
    private final KitRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("kit");
    private final Map<String, Kit> kits = new HashMap<>();

    public KitService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database)
    {
        super(plugin);
        this.config = config;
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

    /**
     * Stores {@code kit} unless a kit with its name already exists.
     *
     * @return Whether it was new.
     */
    public boolean importKit(Kit kit)
    {
        final String key = normalize(kit.name());

        if (kits.putIfAbsent(key, kit) != null)
            return false;

        enqueue(repository.saveKit(kit), key);
        return true;
    }

    public void deleteKit(String name)
    {
        final String key = normalize(name);

        if (kits.remove(key) != null)
            enqueue(repository.deleteKit(name), key);
    }

    /**
     * Copies of the items in {@code kit} that TFM's item scan still accepts, so a kit saved before
     * a new scanner rule can't slip past it.
     */
    public List<ItemStack> acceptedItems(Kit kit)
    {
        return kit.items()
                  .stream()
                  .filter(item -> !plugin.itemValidator().isCursed(item))
                  .map(ItemStack::clone)
                  .toList();
    }

    /**
     * Gives {@code player} the {@link #acceptedItems} of {@code kit}. What doesn't fit drops at their feet.
     *
     * @return How many items the scan rejected.
     */
    public int giveKit(Player player, Kit kit)
    {
        final List<ItemStack> accepted = acceptedItems(kit);

        player.getInventory()
              .addItem(accepted.toArray(ItemStack[]::new))
              .values()
              .forEach(overflow -> player.getWorld().dropItem(player.getLocation(), overflow));

        return kit.items().size() - accepted.size();
    }

    /**
     * Gives {@code player} {@code kit} and tells them, warning about any items the scan left out.
     * {@code /kit <name>} and {@code [Kit]} signs both go through here.
     */
    public void receiveKit(Player player, Kit kit)
    {
        final int skipped = giveKit(player, kit);

        tell(player, "<success>Received kit <highlight><kit></highlight>.",
                Placeholder.unparsed("kit", kit.name()));
        warnSkipped(player, skipped);
    }

    public void warnSkipped(Player player, int skipped)
    {
        if (skipped > 0)
            tell(player, "<red><count> item(s) in that kit failed the item scan and were left out.",
                    Placeholder.unparsed("count", String.valueOf(skipped)));
    }

    /**
     * getHolder(false), because a plain getHolder() snapshots a chest or barrel on every click.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event)
    {
        if (event.getView().getTopInventory().getHolder(false) instanceof KitPreview)
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event)
    {
        if (event.getView().getTopInventory().getHolder(false) instanceof KitPreview)
            event.setCancelled(true);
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

    private void tell(Player player, String message, TagResolver... resolvers)
    {
        player.sendMessage(MiniMessage.miniMessage().deserialize(message, config.getMessageColors(), TagResolver.resolver(resolvers)));
    }
}
