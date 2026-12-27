package me.totalfreedom.sundries.mail;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import reactor.core.publisher.Mono;

import me.totalfreedom.sundries.config.ConfigEntry;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;
import me.totalfreedom.totalfreedommod.sql.PersistenceQueue;

public class MailService extends FreedomService
{
    private static final long SAVE_TIMEOUT_MILLIS = 5000L;
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final MainConfig config;
    private final MailRepository repository;
    private final PersistenceQueue writes = new PersistenceQueue("mail");
    // Recipient, then mail id, so a row loaded at startup can't duplicate a mail sent meanwhile
    private final Map<UUID, Map<UUID, Mail>> inboxes = new HashMap<>();
    // Not cleared on quit, so relogging doesn't reset the per-minute limit
    private final Map<UUID, Deque<Instant>> recentSends = new HashMap<>();

    public MailService(FreedomPlugin plugin, MainConfig config, SundriesDatabase database)
    {
        super(plugin);
        this.config = config;
        this.repository = new MailRepository(database);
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
        if (message.length() > config.getInteger(ConfigEntry.MAIL_MAX_LENGTH))
            return SendResult.TOO_LONG;

        if (inboxes.getOrDefault(recipient, Map.of()).size() >= config.getInteger(ConfigEntry.MAIL_MAX_INBOX))
            return SendResult.INBOX_FULL;

        if (!bypassRateLimit && !consumeSend(sender))
            return SendResult.RATE_LIMITED;

        deliver(sender, recipient, message);
        return SendResult.SENT;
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

    private Map<UUID, Mail> inbox(UUID recipient)
    {
        return inboxes.computeIfAbsent(recipient, uuid -> new HashMap<>());
    }

    private void deliver(UUID sender, UUID recipient, String message)
    {
        final Mail mail = new Mail(UUID.randomUUID(), recipient, sender, message, Instant.now(), false);

        inbox(recipient).put(mail.id(), mail);
        enqueue(repository.saveMail(mail), String.format("save mail %s", mail.id()));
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
