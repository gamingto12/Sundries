package me.totalfreedom.sundries.kit;

import java.sql.*;
import java.util.*;

import org.bukkit.inventory.ItemStack;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.util.FLog;

public class KitRepository
{
    private final SundriesDatabase database;

    public KitRepository(SundriesDatabase database)
    {
        this.database = database;
    }

    public void createTable() throws SQLException
    {
        try (Connection connection = database.borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS kit (
                        name TEXT NOT NULL COLLATE NOCASE PRIMARY KEY,
                        creator TEXT NOT NULL,
                        items BLOB NOT NULL
                    )""");
        }
    }

    public Mono<List<Kit>> loadKits()
    {
        return Mono.fromCallable(() ->
        {
            final List<Kit> kits = new ArrayList<>();

            try (Connection connection = database.borrowConnection();
                 Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery("SELECT name, creator, items FROM kit"))
            {
                while (results.next())
                    readKit(results).ifPresent(kits::add);
            }

            return kits;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> saveKit(Kit kit)
    {
        // Serialized here, on the caller's thread, rather than inside the async write
        final byte[] items = ItemStack.serializeItemsAsBytes(kit.items());

        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement(
                        "INSERT OR REPLACE INTO kit (name, creator, items) VALUES (?, ?, ?)"))
            {
                statement.setString(1, kit.name());
                statement.setString(2, kit.creator().toString());
                statement.setBytes(3, items);
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> deleteKit(String name)
    {
        return Mono.<Void>fromCallable(() ->
        {
            try (Connection connection = database.borrowConnection();
                 PreparedStatement statement = connection.prepareStatement("DELETE FROM kit WHERE name = ?"))
            {
                statement.setString(1, name);
                statement.executeUpdate();
            }
            return null;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Skips a kit whose items can't be read, so one bad row doesn't lose every other kit.
     */
    private static Optional<Kit> readKit(ResultSet results) throws SQLException
    {
        final String name = results.getString("name");

        try
        {
            return Optional.of(new Kit(name,
                    UUID.fromString(results.getString("creator")),
                    List.of(ItemStack.deserializeItemsFromBytes(results.getBytes("items")))));
        }
        catch (RuntimeException ex)
        {
            FLog.error("Skipped kit %s, which could not be read: %s", name, ex.getMessage());
            return Optional.empty();
        }
    }
}
