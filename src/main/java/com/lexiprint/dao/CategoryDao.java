package com.lexiprint.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CategoryDao {
    public record CategoryCount(String name, int count) { }

    private final Db db;

    public CategoryDao(Db db) {
        this.db = db;
    }

    /** Part-of-speech categories are derived from the meanings table, so they can never go stale. */
    public List<CategoryCount> partsOfSpeech() throws SQLException {
        return counts("SELECT part_of_speech, COUNT(DISTINCT word_id) FROM meanings "
                + "GROUP BY part_of_speech ORDER BY part_of_speech");
    }

    public List<CategoryCount> custom() throws SQLException {
        return counts("SELECT c.name, COUNT(wc.word_id) FROM categories c "
                + "LEFT JOIN word_categories wc ON wc.category_id = c.id GROUP BY c.id, c.name ORDER BY c.name");
    }

    public boolean exists(String name) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT 1 FROM categories WHERE name = ?", name);
             ResultSet r = s.executeQuery()) {
            return r.next();
        }
    }

    public void create(String name) throws SQLException {
        try (Connection c = db.connect()) {
            Db.update(c, "INSERT INTO categories (name) VALUES (?)", name);
        }
    }

    /** Words in a category: the query uses idx_pos or idx_category. */
    public List<String> words(String category, boolean isPartOfSpeech) throws SQLException {
        String sql = isPartOfSpeech
                ? "SELECT DISTINCT w.word FROM meanings m JOIN words w ON w.id = m.word_id WHERE m.part_of_speech = ?"
                : "SELECT w.word FROM categories c JOIN word_categories wc ON wc.category_id = c.id "
                        + "JOIN words w ON w.id = wc.word_id WHERE c.name = ?";
        List<String> words = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, sql, category);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                words.add(r.getString(1));
            }
        }
        return words;
    }

    private List<CategoryCount> counts(String sql) throws SQLException {
        List<CategoryCount> result = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, sql);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                result.add(new CategoryCount(r.getString(1), r.getInt(2)));
            }
        }
        return result;
    }
}
