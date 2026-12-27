package me.totalfreedom.sundries.util;

import net.kyori.adventure.text.Component;

import me.totalfreedom.totalfreedommod.cmd.MessageUtils;
import me.totalfreedom.totalfreedommod.config.ConfigEntry;

/**
 * Formats text a player typed, such as a private message or a mail, under the same rules as
 * public chat: & codes and MiniMessage colors and decorations as far as TFM's chat settings allow,
 * and never click, hover, or other interactive tags.
 */
public final class ChatFormatting
{
    private ChatFormatting() {}

    public static Component format(String message)
    {
        return MessageUtils.formatChat(message,
                ConfigEntry.VAULT_CHAT_ALLOW_COLOR_FORMATTING.getBoolean(),
                ConfigEntry.VAULT_CHAT_ALLOW_SPECIAL_FORMATTING.getBoolean());
    }
}
