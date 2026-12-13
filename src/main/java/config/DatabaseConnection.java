package config;

import exception.DatabaseConnectionException;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Central place that opens JDBC connections.
 * Settings are read once from src/main/resources/database.properties.
 */
public final class DatabaseConnection {

    private static final String PROPERTIES_FILE = "database.properties";
    private static final Properties PROPS = new Properties();
    private static boolean loaded = false;

    private DatabaseConnection() {
        // utility class - no instances
    }

    private static synchronized void load() throws DatabaseConnectionException {
        if (loaded) {
            return;
        }
        try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
            if (in == null) {
                throw new DatabaseConnectionException(PROPERTIES_FILE + " not found in src/main/resources.");
            }
            PROPS.load(in);
        } catch (IOException e) {
            throw new DatabaseConnectionException("Could not read " + PROPERTIES_FILE + ": " + e.getMessage(), e);
        }
        String driver = PROPS.getProperty("db.driver");
        if (driver != null && !driver.isBlank()) {
            try {
                Class.forName(driver.trim());
            } catch (ClassNotFoundException e) {
                throw new DatabaseConnectionException(
                        "JDBC driver " + driver + " not found. Run 'Reload Maven Project' so Maven downloads it.", e);
            }
        }
        loaded = true;
    }

    /** Opens a NEW connection. Always call it inside try-with-resources. */
    public static Connection getConnection() throws DatabaseConnectionException {
        load();
        try {
            return DriverManager.getConnection(
                    PROPS.getProperty("db.url"),
                    PROPS.getProperty("db.user"),
                    PROPS.getProperty("db.password"));
        } catch (SQLException e) {
            throw new DatabaseConnectionException(
                    "Cannot connect to MySQL (" + e.getMessage() + "). Check database.properties and that MySQL is running.", e);
        }
    }

    /** @return true when a connection can be opened. */
    public static boolean testConnection() {
        try (Connection con = getConnection()) {
            return con.isValid(3);
        } catch (DatabaseConnectionException | SQLException e) {
            System.err.println("[DB] " + e.getMessage());
            return false;
        }
    }
}
