package com.lexiprint.tools;

import com.lexiprint.dao.Db;
import com.lexiprint.dao.WordDao;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Rebuilds the database: runs db/schema.sql, a seed file and the demo profiles through JDBC.
 * Reading the files as UTF-8 here avoids Windows shells damaging the IPA symbols.
 */
public class InitDb {
    public static void main(String[] args) throws Exception {
        String seed = Files.exists(Path.of("db/seed.sql")) ? "db/seed.sql" : "db/seed-mini.sql";
        Db db = new Db(Db.loadConfig());
        try (Connection c = db.connect()) {
            for (String file : new String[] {"db/schema.sql", seed, "db/demo_profiles.sql"}) {
                run(c, Path.of(file));
            }
        }
        new WordDao(db).saveAllSoundCodes();   // SQL cannot run our Java encoders
        System.out.println("Saved Soundex and Metaphone codes");
    }

    /** A statement ends at a line that ends with ';'. Lines starting with -- are comments. */
    private static void run(Connection c, Path file) throws IOException, SQLException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        StringBuilder sql = new StringBuilder();
        // These are our own fixed script files with no user input, so a plain Statement is safe.
        try (Statement statement = c.createStatement()) {
            for (String line : lines) {
                if (line.startsWith("--") || line.isBlank()) {
                    continue;
                }
                sql.append(line).append('\n');
                if (line.stripTrailing().endsWith(";")) {
                    statement.execute(sql.toString());
                    sql.setLength(0);
                }
            }
        }
        System.out.println("Ran " + file);
    }
}
