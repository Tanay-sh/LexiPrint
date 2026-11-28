package com.lexiprint.dao;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

/** Reads config.properties and hands out JDBC connections. */
public class Db {
    private final Properties config;

    public Db(Properties config) {
        this.config = config;
    }

    /** -Dlexiprint.config=path overrides the default file name. */
    public static Properties loadConfig() throws IOException {
        Path file = Path.of(System.getProperty("lexiprint.config", "config.properties"));
        if (!Files.exists(file)) {
            throw new IOException("Missing " + file + " - copy config.example.properties to config.properties");
        }
        Properties config = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            config.load(reader);
        }
        return config;
    }

    // ponytail: a new connection per request; add a pool if there were many users.
    public Connection connect() throws SQLException {
        return DriverManager.getConnection(config.getProperty("db.url"),
                config.getProperty("db.user"), config.getProperty("db.password"));
    }

    /** Builds a PreparedStatement and fills the ? marks in order. */
    public static PreparedStatement prepare(Connection c, String sql, Object... values) throws SQLException {
        PreparedStatement statement = c.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS);
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
        return statement;
    }

    /** Runs one INSERT / UPDATE / DELETE. */
    public static void update(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepare(c, sql, values)) {
            statement.executeUpdate();
        }
    }

    /** Runs one INSERT and returns the new AUTO_INCREMENT id. */
    public static int insert(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = prepare(c, sql, values)) {
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }
}
