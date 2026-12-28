package me.totalfreedom.sundries.sign;

import java.util.*;

import org.bukkit.block.Sign;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * Essentials-style signs. A working sign has its {@code [Name]} in dark blue, written the same way
 * Essentials wrote it, so signs placed while Essentials ran keep working.
 */
public class SignService extends FreedomService
{
    // A working sign's first line starts with dark blue, in legacy form
    private static final String WORKING_PREFIX = "§1";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final MainConfig config;
    private final Map<String, SignHandler> handlers = new HashMap<>();
    // When each player last used a sign, for the per-second limit
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public SignService(FreedomPlugin plugin, MainConfig config)
    {
        super(plugin);
        this.config = config;
    }

    @Override
    public void onStart() {}

    @Override
    public void onStop()
    {
        lastUse.clear();
    }

    public void register(SignHandler handler)
    {
        handlers.put(handler.name().toLowerCase(Locale.ROOT), handler);
    }

    /**
     * Turns a typed {@code [Name]} into a working sign, or marks it dark red and says why the
     * player can't make it.
     */
    @EventHandler(ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event)
    {
        final Optional<SignHandler> handler = Optional.ofNullable(event.line(0))
                                                      .map(PLAIN::serialize)
                                                      .flatMap(this::handlerNamed);

        if (handler.isEmpty())
            return;

        final Player player = event.getPlayer();
        final SignHandler found = handler.get();
        final Optional<String> problem = plugin.ranks().hasPermission(player, found.permission())
                ? found.validate(optionLines(event.lines()))
                : Optional.of("<red>You don't have permission to make that sign.");

        event.line(0, Component.text(String.format("[%s]", found.name()),
                problem.isEmpty() ? NamedTextColor.DARK_BLUE : NamedTextColor.DARK_RED));
        problem.ifPresent(message -> tell(player, message));
    }

    /**
     * Right-clicking a working sign uses it. The click is cancelled, so the sign's editor doesn't open.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event)
    {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND)
            return;

        // getState(false), because a snapshot copies the whole block entity on every click
        if (event.getClickedBlock() == null || !(event.getClickedBlock().getState(false) instanceof Sign sign))
            return;

        final Player player = event.getPlayer();
        final SignSide side = sign.getSide(sign.getInteractableSideFor(player));
        final Optional<SignHandler> handler = workingHandler(side.line(0));

        if (handler.isEmpty())
            return;

        event.setCancelled(true);

        if (!plugin.ranks().hasPermission(player, handler.get().permission()))
        {
            tell(player, "<red>You don't have permission to use that sign.");
            return;
        }

        if (consumeUse(player))
            handler.get()
                   .use(player, optionLines(side.lines()))
                   .ifPresent(message -> tell(player, message));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event)
    {
        lastUse.remove(event.getPlayer().getUniqueId());
    }

    private Optional<SignHandler> workingHandler(Component firstLine)
    {
        final String legacy = LEGACY.serialize(firstLine);

        return legacy.startsWith(WORKING_PREFIX)
                ? handlerNamed(legacy.substring(WORKING_PREFIX.length()))
                : Optional.empty();
    }

    /**
     * The handler for {@code [Name]}, matching the name in any case, as Essentials did.
     */
    private Optional<SignHandler> handlerNamed(String text)
    {
        final String trimmed = text.trim();

        if (trimmed.length() < 3 || !trimmed.startsWith("[") || !trimmed.endsWith("]"))
            return Optional.empty();

        return Optional.ofNullable(handlers.get(trimmed.substring(1, trimmed.length() - 1).toLowerCase(Locale.ROOT)));
    }

    /**
     * Uses at most {@code signs.uses_per_second} a second per player, as Essentials allowed.
     */
    private boolean consumeUse(Player player)
    {
        final long now = System.currentTimeMillis();
        final long gap = 1000L / Math.max(1, config.getInteger(ConfigEntry.SIGNS_USES_PER_SECOND));

        if (now - lastUse.getOrDefault(player.getUniqueId(), 0L) < gap)
            return false;

        lastUse.put(player.getUniqueId(), now);
        return true;
    }

    /**
     * The three lines under the name as plain text, so colors Essentials added, such as a green
     * {@code Everyone}, don't get in the way.
     */
    private static List<String> optionLines(List<Component> lines)
    {
        return lines.stream()
                    .skip(1)
                    .map(PLAIN::serialize)
                    .map(String::trim)
                    .toList();
    }

    private void tell(Player player, String message)
    {
        player.sendMessage(MiniMessage.miniMessage().deserialize(message, config.getMessageColors()));
    }
}
