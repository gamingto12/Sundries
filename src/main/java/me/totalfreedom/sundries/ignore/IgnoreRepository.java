package me.totalfreedom.sundries.ignore;

import java.sql.*;
import java.util.*;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import me.totalfreedom.sundries.sql.SundriesDatabase;

public class IgnoreRepository
{
    private final SundriesDatabase database;

    public IgnoreRepository(SundriesDatabase database)
    {
        this.database = database;
    }

    public void createTable() throws SQLException
    {
        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS ignored_player (
                        uuid TEXT NOT NULL,
                        ignored TEXT NOT NULL,
                        PRIMARY KEY (uuid, ignored)
                    )""");
        }
    }

    /**
     * @return Who each player ignores, by the ignoring player.
     */
    public Map<UUID, Set<UUID>> loadIgnored() throws SQLException
    {
        final Map<UUID, Set<UUID>> ignored = new HashMap<>();

        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT * FROM ignored_player"))
        {
            while (results.next())
                ignored.computeIfAbsent(UUID.fromString(results.getString("uuid")), key -> new HashSet<>())
                       .add(UUID.fromString(results.getString("ignored")));
        }

        return ignored;
    }

    public Mono<Void> setIgnored(UUID uuid, UUID target, boolean ignored)
    {
        final String sql = ignored
                ? "INSERT OR IGNORE INTO ignored_player (uuid, ignored) VALUES (?, ?)"
                : "DELETE FROM ignored_player WHERE uuid = ? AND ignored = ?";

        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement(sql))
            {
                statement.setString(1, uuid.toString());
                statement.setString(2, target.toString());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
