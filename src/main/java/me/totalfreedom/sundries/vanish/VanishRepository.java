package me.totalfreedom.sundries.vanish;

import java.sql.*;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import me.totalfreedom.sundries.sql.SundriesDatabase;

public class VanishRepository
{
    private final SundriesDatabase database;

    public VanishRepository(SundriesDatabase database)
    {
        this.database = database;
    }

    public void createTable() throws SQLException
    {
        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("CREATE TABLE IF NOT EXISTS vanished (name TEXT PRIMARY KEY, silent INTEGER NOT NULL, since INTEGER NOT NULL DEFAULT 0)");
        }

        database.addColumnIfMissing("vanished", "since", "INTEGER NOT NULL DEFAULT 0");
    }

    /**
     * @return The lowercased name of every vanished player, to how and when they vanished.
     */
    public Map<String, VanishState> loadAll() throws SQLException
    {
        final Map<String, VanishState> vanished = new HashMap<>();

        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT name, silent, since FROM vanished"))
        {
            while (results.next())
                vanished.put(results.getString("name"),
                        new VanishState(results.getBoolean("silent"), Instant.ofEpochMilli(results.getLong("since"))));
        }

        return vanished;
    }

    public Mono<Void> save(String name, VanishState state)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement("INSERT OR REPLACE INTO vanished (name, silent, since) VALUES (?, ?, ?)"))
            {
                statement.setString(1, name);
                statement.setBoolean(2, state.silent());
                statement.setLong(3, state.since().toEpochMilli());
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> delete(String name)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement("DELETE FROM vanished WHERE name = ?"))
            {
                statement.setString(1, name);
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
