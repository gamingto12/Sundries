package me.totalfreedom.sundries.mail;

import java.sql.*;
import java.time.Instant;
import java.util.*;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;

public class MailRepository
{
    private final SundriesDatabase database;

    public MailRepository(SundriesDatabase database)
    {
        this.database = database;
    }

    public void createTable() throws SQLException
    {
        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS mail (
                        id TEXT NOT NULL PRIMARY KEY,
                        recipient TEXT NOT NULL,
                        sender TEXT NOT NULL,
                        message TEXT NOT NULL,
                        sent_at INTEGER NOT NULL,
                        is_read INTEGER NOT NULL DEFAULT 0
                    )""");
        }
    }

    public Mono<List<Mail>> loadMail()
    {
        return Mono.fromCallable(() ->
        {
            final List<Mail> mail = new ArrayList<>();

            try (Connection connection = database.borrowConnection();
                 Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(
                        "SELECT id, recipient, sender, message, sent_at, is_read FROM mail"))
            {
                while (results.next())
                    readMail(results).ifPresent(mail::add);
            }

            return mail;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> saveMail(Mail mail)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO mail (id, recipient, sender, message, sent_at, is_read) VALUES (?, ?, ?, ?, ?, ?)"))
            {
                statement.setString(1, mail.id().toString());
                statement.setString(2, mail.recipient().toString());
                statement.setString(3, mail.sender().toString());
                statement.setString(4, mail.message());
                statement.setLong(5, mail.sentAt().toEpochMilli());
                statement.setBoolean(6, mail.read());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> markAllRead(UUID recipient)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement(
                        "UPDATE mail SET is_read = 1 WHERE recipient = ?"))
            {
                statement.setString(1, recipient.toString());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> deleteMail(UUID id)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement("DELETE FROM mail WHERE id = ?"))
            {
                statement.setString(1, id.toString());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> clearInbox(UUID recipient)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement("DELETE FROM mail WHERE recipient = ?"))
            {
                statement.setString(1, recipient.toString());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Skips a mail whose row can't be read, so one bad row doesn't lose the rest.
     */
    private static Optional<Mail> readMail(ResultSet results) throws SQLException
    {
        final String id = results.getString("id");

        try
        {
            return Optional.of(new Mail(UUID.fromString(id),
                    UUID.fromString(results.getString("recipient")),
                    UUID.fromString(results.getString("sender")),
                    results.getString("message"),
                    Instant.ofEpochMilli(results.getLong("sent_at")),
                    results.getBoolean("is_read")));
        }
        catch (RuntimeException ex)
        {
            FLog.error("Skipped mail %s, which could not be read: %s", id, ex.getMessage());
            return Optional.empty();
        }
    }
}
