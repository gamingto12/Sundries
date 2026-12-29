package me.totalfreedom.sundries.welcome;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * The message each player sees when they join.
 */
public class WelcomeService extends FreedomService
{
    private final MainConfig config;

    public WelcomeService(FreedomPlugin plugin, MainConfig config)
    {
        super(plugin);
        this.config = config;
    }

    @Override
    public void onStart() {}

    @Override
    public void onStop() {}

    /**
     * LOW, so it comes before the unread mail notice. The count leaves out vanished admins the
     * player can't see.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        final Player player = event.getPlayer();
        final String message = config.getString(ConfigEntry.WELCOME_MESSAGE).strip();

        if (message.isEmpty())
            return;

        player.sendMessage(MiniMessage.miniMessage().deserialize(message,
                config.getMessageColors(),
                Placeholder.unparsed("player", player.getName()),
                Placeholder.unparsed("online", String.valueOf(plugin.vanish().visiblePlayersFor(player).size()))));
    }
}
