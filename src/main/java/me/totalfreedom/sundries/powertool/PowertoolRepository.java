package me.totalfreedom.sundries.powertool;

import java.sql.*;
import java.util.*;

import org.bukkit.Material;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import me.totalfreedom.sundries.sql.SundriesDatabase;

public class PowertoolRepository
{
    private final SundriesDatabase database;

    public PowertoolRepository(SundriesDatabase database)
    {
        this.database = database;
    }

    public void createTables() throws SQLException
    {
        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS powertool (
                        uuid TEXT NOT NULL,
                        material TEXT NOT NULL,
                        command TEXT NOT NULL,
                        PRIMARY KEY (uuid, material)
                )""");
            statement.execute("CREATE TABLE IF NOT EXISTS powertools_disabled (uuid TEXT PRIMARY KEY)");
        }
    }

    public Map<UUID, Map<Material, String>> loadPowertools() throws SQLException
    {
        final Map<UUID, Map<Material, String>> powertools = new HashMap<>();

        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT * FROM powertool"))
        {
            while (results.next())
            {
                final UUID uuid = UUID.fromString(results.getString("uuid"));
                final String command = results.getString("command");

                // Skips an item that a Minecraft update renamed or removed
                Optional.ofNullable(Material.getMaterial(results.getString("material")))
                        .ifPresent(material -> powertools.computeIfAbsent(uuid, key -> new EnumMap<>(Material.class))
                                                         .put(material, command));
            }
        }

        return powertools;
    }

    public Set<UUID> loadDisabled() throws SQLException
    {
        final Set<UUID> uuids = new HashSet<>();

        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT uuid FROM powertools_disabled"))
        {
            while (results.next())
                uuids.add(UUID.fromString(results.getString("uuid")));
        }

        return uuids;
    }

    public Mono<Void> savePowertool(UUID uuid, Material material, String command)
    {
        return update("INSERT OR REPLACE INTO powertool (uuid, material, command) VALUES (?, ?, ?)",
                uuid.toString(), material.name(), command);
    }

    public Mono<Void> deletePowertool(UUID uuid, Material material)
    {
        return update("DELETE FROM powertool WHERE uuid = ? AND material = ?", uuid.toString(), material.name());
    }

    public Mono<Void> setDisabled(UUID uuid, boolean disabled)
    {
        return update(disabled
                ? "INSERT OR IGNORE INTO powertools_disabled (uuid) VALUES (?)"
                : "DELETE FROM powertools_disabled WHERE uuid = ?", uuid.toString());
    }

    private Mono<Void> update(String sql, String... values)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement(sql))
            {
                // Indexed, since JDBC parameters are numbered from 1
                for (int i = 0; i < values.length; i++)
                    statement.setString(i + 1, values[i]);

                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
