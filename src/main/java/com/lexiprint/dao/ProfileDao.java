package com.lexiprint.dao;

import com.lexiprint.model.Profile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Profiles and their favourite words. */
public class ProfileDao {
    private final Db db;

    public ProfileDao(Db db) {
        this.db = db;
    }

    public List<Profile> all() throws SQLException {
        List<Profile> profiles = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT id, name FROM profiles ORDER BY id");
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                profiles.add(new Profile(r.getInt(1), r.getString(2)));
            }
        }
        return profiles;
    }

    public boolean exists(int id) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT 1 FROM profiles WHERE id = ?", id);
             ResultSet r = s.executeQuery()) {
            return r.next();
        }
    }

    public boolean nameTaken(String name) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT 1 FROM profiles WHERE name = ?", name);
             ResultSet r = s.executeQuery()) {
            return r.next();
        }
    }

    public Profile create(String name) throws SQLException {
        try (Connection c = db.connect()) {
            return new Profile(Db.insert(c, "INSERT INTO profiles (name) VALUES (?)", name), name);
        }
    }

    public List<String> favorites(int profileId) throws SQLException {
        List<String> words = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT w.word FROM favorites f JOIN words w ON w.id = f.word_id "
                     + "WHERE f.profile_id = ? ORDER BY w.word", profileId);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                words.add(r.getString(1));
            }
        }
        return words;
    }

    public void addFavorite(int profileId, int wordId) throws SQLException {
        try (Connection c = db.connect()) {
            Db.update(c, "INSERT IGNORE INTO favorites (profile_id, word_id) VALUES (?, ?)", profileId, wordId);
        }
    }

    public void removeFavorite(int profileId, int wordId) throws SQLException {
        try (Connection c = db.connect()) {
            Db.update(c, "DELETE FROM favorites WHERE profile_id = ? AND word_id = ?", profileId, wordId);
        }
    }
}
