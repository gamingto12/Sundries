package me.totalfreedom.sundries.mail;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.IntStream;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import reactor.core.publisher.Mono;

import me.totalfreedom.api.player.IPlayerData;
import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.ignore.IgnoreService;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.ChatFormatting;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

public class MailService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);
    private static final int MAIL_PER_PAGE = 8;
    private static final DateTimeFormatter SENT_FORMAT = DateTimeFormatter.ofPattern("MMM d, HH:mm 'UTC'")
                                                                          .withZone(ZoneOffset.UTC);

    public static final UUID CONSOLE_SENDER = new UUID(0L, 0L);

    private final MainConfig config;
    private final MailRepository repository;
    private final IgnoreService ignores;
    private final PersistenceQueue writes = new PersistenceQueue("mail");
    // Recipient, then mail id, so a row loaded at startup can't duplicate a mail sent meanwhile
    private final Map<UUID, Map<UUID, Mail>> inboxes = new HashMap<>();
    // Not cleared on quit, so relogging doesn't reset the per-minute limit
    private final Map<UUID, Deque<Instant>> recentSends = new HashMap<>();

    public MailService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database, IgnoreService ignores)
    {
        super(plugin);
        this.config = config;
        this.repository = new MailRepository(database);
        this.ignores = ignores;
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
            FLog.error("Could not create the mail table, so mail won't be saved.");
            FLog.error(ex);
        }

        plugin.database().readAsync("Sundries/loadMail", repository.loadMail(),
                loaded -> loaded.forEach(mail -> inbox(mail.recipient()).putIfAbsent(mail.id(), mail)),
                () -> {});
    }

    @Override
    public void onStop()
    {
        writes.await(SAVE_TIMEOUT_MILLIS);
        inboxes.clear();
        recentSends.clear();
    }

    /**
     * @return {@code recipient}'s mail, oldest first, which is the order {@code /mail read} numbers it in.
     */
    public List<Mail> getInbox(UUID recipient)
    {
        return inboxes.getOrDefault(recipient, Map.of())
                      .values()
                      .stream()
                      .sorted(Comparator.comparing(Mail::sentAt))
                      .toList();
    }

    public long countUnread(UUID recipient)
    {
        return inboxes.getOrDefault(recipient, Map.of())
                      .values()
                      .stream()
                      .filter(mail -> !mail.read())
                      .count();
    }

    /**
     * Checks the length, the recipient's inbox cap, and, unless {@code bypassRateLimit}, the
     * sender's per-minute limit, then delivers. A refused mail doesn't count toward the limit.
     */
    public SendResult send(UUID sender, UUID recipient, String message, boolean bypassRateLimit)
    {
        if (isTooLong(message))
            return SendResult.TOO_LONG;

        if (isInboxFull(recipient))
            return SendResult.INBOX_FULL;

        if (!bypassRateLimit && !consumeSend(sender))
            return SendResult.RATE_LIMITED;

        // Reads as sent, so an ignored player can't tell
        if (!isIgnored(sender, recipient))
            deliver(sender, recipient, message);

        return SendResult.SENT;
    }

    /**
     * Stores {@code mail} as it is, read state and send time included, past the inbox cap and
     * without notifying anyone, unless a mail with its id is already stored.
     *
     * @return Whether it was new.
     */
    public boolean importMail(Mail mail)
    {
        if (inbox(mail.recipient()).putIfAbsent(mail.id(), mail) != null)
            return false;

        enqueue(repository.saveMail(mail), String.format("import mail %s", mail.id()));
        return true;
    }

    public void markAllRead(UUID recipient)
    {
        if (countUnread(recipient) == 0)
            return;

        inbox(recipient).replaceAll((id, mail) -> mail.markedRead());
        enqueue(repository.markAllRead(recipient), String.format("mark mail read for %s", recipient));
    }

    /**
     * @param index 1-based, as {@code /mail read} numbers it.
     * @return Whether there was a mail at that index.
     */
    public boolean deleteMail(UUID recipient, int index)
    {
        final List<Mail> inbox = getInbox(recipient);

        if (index < 1 || index > inbox.size())
            return false;

        final Mail mail = inbox.get(index - 1);
        inbox(recipient).remove(mail.id());
        enqueue(repository.deleteMail(mail.id()), String.format("delete mail %s", mail.id()));
        return true;
    }

    /**
     * @return How many mails were removed.
     */
    public int clearInbox(UUID recipient)
    {
        final int removed = Optional.ofNullable(inboxes.remove(recipient))
                                    .map(Map::size)
                                    .orElse(0);

        if (removed > 0)
            enqueue(repository.clearInbox(recipient), String.format("clear the inbox of %s", recipient));

        return removed;
    }

    public boolean isTooLong(String message)
    {
        return message.length() > config.getInteger(ConfigEntry.MAIL_MAX_LENGTH);
    }

    /**
     * Mails everyone who joined in the last {@code mail.sendall_days}, apart from the sender
     * and anyone whose inbox is full. It loads every player record TFM has, so it's for the odd
     * announcement only.
     *
     * @return How many players got it.
     */
    public int sendToActive(UUID sender, String message)
    {
        final long cutoff = Instant.now()
                                   .minus(Duration.ofDays(config.getInteger(ConfigEntry.MAIL_SENDALL_DAYS)))
                                   .getEpochSecond();

        final List<UUID> recipients = plugin.players()
                                            .getAllData()
                                            .stream()
                                            .filter(data -> data.getLastJoinUnix() >= cutoff)
                                            .map(IPlayerData::getUuid)
                                            .filter(recipient -> !recipient.equals(sender))
                                            .filter(recipient -> !isInboxFull(recipient))
                                            .toList();

        recipients.forEach(recipient -> deliver(sender, recipient, message));
        return recipients.size();
    }

    /**
     * Shows one page of {@code player}'s mail, oldest first, then marks all of it read.
     */
    public void showInbox(Player player, int page)
    {
        final List<Mail> inbox = getInbox(player.getUniqueId());

        if (inbox.isEmpty())
        {
            tell(player, "<success>Your inbox is empty.");
            return;
        }

        final int pages = (inbox.size() + MAIL_PER_PAGE - 1) / MAIL_PER_PAGE;

        if (page < 1 || page > pages)
        {
            tell(player, "<red>Pick a page from 1 to <pages>.",
                    Placeholder.unparsed("pages", String.valueOf(pages)));
            return;
        }

        tell(player, "<success>Mail (page <page>/<pages>):",
                Placeholder.unparsed("page", String.valueOf(page)),
                Placeholder.unparsed("pages", String.valueOf(pages)));

        final int first = (page - 1) * MAIL_PER_PAGE;

        IntStream.range(first, Math.min(first + MAIL_PER_PAGE, inbox.size()))
                 .forEach(index -> showMail(player, index + 1, inbox.get(index)));

        if (pages > 1)
            tell(player, "<highlight><previous></highlight> <gray>|</gray> <highlight><next></highlight>",
                    Placeholder.component("previous", pageButton(player, "[« Previous]", page - 1, page > 1)),
                    Placeholder.component("next", pageButton(player, "[Next »]", page + 1, page < pages)));

        tell(player, "<gray>Delete one with /mail clear \\<number>, or everything with /mail clear.");
        markAllRead(player.getUniqueId());
    }

    /**
     * Tells {@code player} how much unread mail they have, with a button that opens it. Says
     * nothing when there's none.
     */
    public void notifyUnread(Player player)
    {
        final long unread = countUnread(player.getUniqueId());

        if (unread == 0)
            return;

        tell(player, "<success>You have <highlight><count></highlight> unread mail. <highlight><read></highlight>",
                Placeholder.unparsed("count", String.valueOf(unread)),
                Placeholder.component("read", readButton(player, "[Read]", 1)));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        notifyUnread(event.getPlayer());
    }

    private Map<UUID, Mail> inbox(UUID recipient)
    {
        return inboxes.computeIfAbsent(recipient, uuid -> new HashMap<>());
    }

    private void deliver(UUID sender, UUID recipient, String message)
    {
        final Mail mail = new Mail(UUID.randomUUID(), recipient, sender, message, Instant.now(), false);

        inbox(recipient).put(mail.id(), mail);
        enqueue(repository.saveMail(mail), String.format("save mail %s", mail.id()));

        Optional.ofNullable(server.getPlayer(recipient))
                .ifPresent(player -> tell(player, "<success>New mail from <highlight><sender></highlight>. <highlight><read></highlight>",
                        Placeholder.unparsed("sender", senderName(sender)),
                        Placeholder.component("read", readButton(player, "[Read]", 1))));
    }

    private boolean isIgnored(UUID sender, UUID recipient)
    {
        return Optional.ofNullable(server.getPlayer(sender))
                       .filter(player -> ignores.isHiddenFrom(recipient, player))
                       .isPresent();
    }

    private boolean isInboxFull(UUID recipient)
    {
        return inboxes.getOrDefault(recipient, Map.of()).size() >= config.getInteger(ConfigEntry.MAIL_MAX_INBOX);
    }

    private void showMail(Player player, int number, Mail mail)
    {
        tell(player, "<gray>#<number></gray> <new><highlight><sender></highlight> <gray>(<sent>)</gray>: <white><message>",
                Placeholder.unparsed("number", String.valueOf(number)),
                Placeholder.parsed("new", mail.read() ? "" : "<success>[new]</success> "),
                Placeholder.unparsed("sender", senderName(mail.sender())),
                Placeholder.unparsed("sent", SENT_FORMAT.format(mail.sentAt())),
                Placeholder.component("message", ChatFormatting.format(mail.message(), mail.sender().equals(CONSOLE_SENDER))));
    }

    /**
     * Grayed out at either end, so that buttons stay in the same place on every page.
     */
    private Component pageButton(Player player, String label, int page, boolean enabled)
    {
        if (!enabled)
            return Component.text(label, NamedTextColor.GRAY);

        return readButton(player, label, page);
    }

    /**
     * A callback rather than a /mail click, because 1.21.6+ clients ask for confirmation before
     * running a permission-gated plugin command from the chat.
     */
    private Component readButton(Player player, String label, int page)
    {
        return Component.text(label)
                        .clickEvent(ClickEvent.callback(audience -> showInbox(player, page),
                                ClickCallback.Options.builder()
                                                     .uses(ClickCallback.UNLIMITED_USES)
                                                     .build()));
    }

    private String senderName(UUID sender)
    {
        if (sender.equals(CONSOLE_SENDER))
            return "Console";

        return Optional.ofNullable(server.getOfflinePlayer(sender).getName())
                       .orElse("Unknown");
    }

    private void tell(Player player, String message, TagResolver... resolvers)
    {
        player.sendMessage(MiniMessage.miniMessage().deserialize(message, config.getMessageColors(), TagResolver.resolver(resolvers)));
    }

    /**
     * A sliding one-minute window: forgets sends older than a minute, then counts what's left.
     *
     * @return Whether {@code sender} may send now. If so, the send is counted.
     */
    private boolean consumeSend(UUID sender)
    {
        final Instant now = Instant.now();
        final Deque<Instant> sends = recentSends.computeIfAbsent(sender, uuid -> new ArrayDeque<>());

        sends.removeIf(sent -> sent.isBefore(now.minus(RATE_WINDOW)));

        if (sends.size() >= config.getInteger(ConfigEntry.MAIL_PER_MINUTE))
            return false;

        sends.addLast(now);
        return true;
    }

    private void enqueue(Mono<Void> write, String action)
    {
        writes.enqueue(write.onErrorResume(ex ->
        {
            FLog.error("Could not %s: %s", action, ex.getMessage());
            return Mono.empty();
        }));
    }
}
