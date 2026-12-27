package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.api.player.IPlayerData;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.mail.MailService;
import me.totalfreedom.sundries.mail.SendResult;

@Command(name = "mail", description = "Send mail to players, even when they're offline.",
        usage = "/mail [read [page] | send <player> <message> | clear [number] | sendall <message>]", aliases = {"email"})
@Permission(permission = "tfm.player.mail", source = SourceType.BOTH)
public class Command_mail extends SundriesCommand
{
    private static final String UNLIMITED = "tfm.admin.mail.unlimited";

    // Only online, visible players, so completion can't show a vanished admin
    @Completer(value = "send", position = 0)
    public List<String> completeRecipient(CommandSender sender, String partial)
    {
        return visibleNames(sender, partial);
    }

    @Callback
    public void readFirstPage(Player sender)
    {
        mail().showInbox(sender, 1);
    }

    @Callback
    @Subcommand("read")
    public void read(Player sender)
    {
        mail().showInbox(sender, 1);
    }

    @Callback
    @Subcommand("read")
    public void readPage(Player sender, int page)
    {
        mail().showInbox(sender, page);
    }

    /**
     * Replies the same way whether the recipient is online, offline, or vanished, so mail can't be
     * used to find out which.
     */
    @Callback
    @Subcommand("send")
    public void send(CommandSender sender, String name, @Greedy String message)
    {
        final Optional<IPlayerData> recipient = Optional.ofNullable(plugin().players().getData(name));

        if (recipient.isEmpty())
        {
            msg(sender, "<red>Nobody by that name has played here.");
            return;
        }

        final SendResult result = mail().send(senderId(sender), recipient.get().getUuid(), message,
                plugin().ranks().hasPermission(sender, UNLIMITED));

        switch (result)
        {
            case SENT -> success(sender, "<success>Mail sent to <highlight><name></highlight>.",
                    Placeholder.unparsed("name", recipient.get().getUsername()));
            case TOO_LONG -> tooLong(sender);
            case INBOX_FULL -> msg(sender, "<red><name>'s inbox is full.",
                    Placeholder.unparsed("name", recipient.get().getUsername()));
            case RATE_LIMITED -> msg(sender, "<red>You're sending mail too fast. Wait a minute and try again.");
        }
    }

    @Callback
    @Subcommand("clear")
    public void clearAll(Player sender)
    {
        final int removed = mail().clearInbox(sender.getUniqueId());

        if (removed == 0)
        {
            msg(sender, "<red>Your inbox is already empty.");
            return;
        }

        success(sender, "<success>Deleted <highlight><count></highlight> mail.",
                Placeholder.unparsed("count", String.valueOf(removed)));
    }

    @Callback
    @Subcommand("clear")
    public void clearOne(Player sender, int number)
    {
        if (!mail().deleteMail(sender.getUniqueId(), number))
        {
            msg(sender, "<red>You don't have a mail #<number>.",
                    Placeholder.unparsed("number", String.valueOf(number)));
            return;
        }

        success(sender, "<success>Deleted mail <highlight>#<number></highlight>.",
                Placeholder.unparsed("number", String.valueOf(number)));
    }

    @Callback
    @Subcommand("sendall")
    @Permission(permission = "tfm.admin.mail.sendall")
    public void sendAll(CommandSender sender, @Greedy String message)
    {
        if (mail().isTooLong(message))
        {
            tooLong(sender);
            return;
        }

        final int count = mail().sendToActive(senderId(sender), message);

        success(sender, "<success>Mail sent to <highlight><count></highlight> players who joined in the last <days> days.",
                Placeholder.unparsed("count", String.valueOf(count)),
                Placeholder.unparsed("days", String.valueOf(sundries().config().getInteger(ConfigEntry.MAIL_SENDALL_DAYS))));
    }

    private MailService mail()
    {
        return services().require(MailService.class);
    }

    private UUID senderId(CommandSender sender)
    {
        return sender instanceof Player player
                ? player.getUniqueId()
                : MailService.CONSOLE_SENDER;
    }

    private void tooLong(CommandSender sender)
    {
        msg(sender, "<red>Mail can be at most <max> characters.",
                Placeholder.unparsed("max", String.valueOf(sundries().config().getInteger(ConfigEntry.MAIL_MAX_LENGTH))));
    }
}
