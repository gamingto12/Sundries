package me.totalfreedom.sundries.sql;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.sql.Statement;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomService;

public class SundriesDatabase extends FreedomService
{
    private static final String FILENAME = "sundries.db";

    private final File dataFolder;

    private HikariDataSource dataSource;

    public SundriesDatabase(FreedomPlugin plugin, File dataFolder)
    {
        super(plugin);
        this.dataFolder = dataFolder;
    }

    @Override
    public void onStart()
    {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(String.format("jdbc:sqlite:%s", new File(dataFolder, FILENAME).getPath()));
        config.setDriverClassName("org.sqlite.JDBC");
        config.setPoolName("Sundries-SQLite");
        config.setMaximumPoolSize(1);
        config.setConnectionTestQuery("SELECT 1");
        config.setMaxLifetime(0);

        try
        {
            dataSource = new HikariDataSource(config);
            FLog.info("Connected to %s.", FILENAME);
            createMigrationTable();
        }
        catch (Exception ex)
        {
            FLog.error("Could not open %s.", FILENAME);
            FLog.error(ex);
        }
    }

    @Override
    public void onStop()
    {
        if (dataSource != null)
            dataSource.close();
    }

    public Connection borrowConnection() throws SQLException
    {
        if (dataSource == null)
            throw new SQLException("The Sundries database is not connected.");

        return dataSource.getConnection();
    }

    /**
     * Adds {@code column} to {@code table} when an older Sundries created the table without it.
     * The names go straight into the SQL, so only ever pass constants.
     */
    public void addColumnIfMissing(String table, String column, String definition) throws SQLException
    {
        if (columnExists(table, column))
            return;

        try (Connection connection = borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute(String.format("ALTER TABLE %s ADD COLUMN %s %s", table, column, definition));
        }
    }

    /**
     * Runs {@code migration} once per database. It shares a transaction with the row that records
     * {@code version}, so a failed migration leaves nothing behind and is retried on the next start.
     * The pool holds a single connection: the migration must use the one it is given and never borrow another.
     */
    public void runOnce(String version, Migration migration) throws SQLException
    {
        try (Connection connection = borrowConnection())
        {
            if (isApplied(connection, version))
                return;

            connection.setAutoCommit(false);
            try
            {
                migration.apply(connection);
                markApplied(connection, version);
                connection.commit();
                FLog.info("Applied migration %s.", version);
            }
            catch (SQLException | RuntimeException ex)
            {
                connection.rollback();
                throw ex;
            }
            finally
            {
                connection.setAutoCommit(true);
            }
        }
    }

    private void createMigrationTable() throws SQLException
    {
        try (Connection connection = borrowConnection();
             Statement statement = connection.createStatement())
        {
            statement.execute("CREATE TABLE IF NOT EXISTS migrations (version TEXT PRIMARY KEY, applied_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    private boolean columnExists(String table, String column) throws SQLException
    {
        try (Connection connection = borrowConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(String.format("PRAGMA table_info(%s)", table)))
        {
            while (results.next())
            {
                if (column.equalsIgnoreCase(results.getString("name")))
                    return true;
            }
        }

        return false;
    }

    private static boolean isApplied(Connection connection, String version) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM migrations WHERE version = ?"))
        {
            statement.setString(1, version);
            try (ResultSet results = statement.executeQuery())
            {
                return results.next();
            }
        }
    }

    private static void markApplied(Connection connection, String version) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO migrations (version) VALUES (?)"))
        {
            statement.setString(1, version);
            statement.executeUpdate();
        }
    }
}
