package me.totalfreedom.sundries.sql;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * A one-off change to existing data, run through {@link SundriesDatabase#runOnce}.
 */
@FunctionalInterface
public interface Migration
{
    void apply(Connection connection) throws SQLException;
}
