package me.totalfreedom.sundries.util;

import net.kyori.adventure.text.Component;

import me.totalfreedom.totalfreedommod.cmd.MessageUtils;
import me.totalfreedom.totalfreedommod.config.ConfigEntry;

/**
 * Formats the text of a private message or a mail. A player's gets the same rules as public chat:
 * & codes and MiniMessage colors and decorations as far as TFM's chat settings allow. The console's
 * always gets both. Neither gets click, hover, or other interactive tags.
 */
public final class ChatFormatting
{
    private ChatFormatting() {}

    public static Component format(String message, boolean fromConsole)
    {
        return MessageUtils.formatChat(message,
                fromConsole || ConfigEntry.VAULT_CHAT_ALLOW_COLOR_FORMATTING.getBoolean(),
                fromConsole || ConfigEntry.VAULT_CHAT_ALLOW_SPECIAL_FORMATTING.getBoolean());
    }
}
