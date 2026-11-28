package com.lexiprint.dao;

import com.lexiprint.model.Step;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The typo history (typo_log) and the per-profile mistake counts (confusion_stats). */
public class TypoDao {
    public record Stat(Step.Kind kind, String typed, String intended, int count) { }
    public record LogEntry(String typed, String chosen, String when) { }

    private final Db db;

    public TypoDao(Db db) {
        this.db = db;
    }

    /** One click: save it in the history and add 1 to the count of each mistake in it. */
    public void log(int profileId, String typed, String chosen, List<Step> mistakes) throws SQLException {
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            Db.update(c, "INSERT INTO typo_log (profile_id, typed, chosen) VALUES (?, ?, ?)",
                    profileId, typed, chosen);
            for (Step mistake : mistakes) {
                // The primary key finds an existing row; if there is one, its count goes up instead.
                Db.update(c, "INSERT INTO confusion_stats (profile_id, kind, typed_part, intended_part, count) "
                                + "VALUES (?, ?, ?, ?, 1) ON DUPLICATE KEY UPDATE count = count + 1",
                        profileId, mistake.kind().name(), mistake.typed(), mistake.intended());
            }
            c.commit();
        }
    }

    public List<Stat> stats(int profileId) throws SQLException {
        List<Stat> stats = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT kind, typed_part, intended_part, count "
                     + "FROM confusion_stats WHERE profile_id = ? "
                     + "ORDER BY count DESC, kind, typed_part, intended_part", profileId);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                stats.add(new Stat(Step.Kind.valueOf(r.getString(1)), r.getString(2), r.getString(3), r.getInt(4)));
            }
        }
        return stats;
    }

    /** Words this profile chose before for exactly this typo (uses idx_profile_typed). */
    public Set<String> pastChoices(int profileId, String typed) throws SQLException {
        Set<String> words = new HashSet<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT chosen FROM typo_log WHERE profile_id = ? AND typed = ?",
                     profileId, typed);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                words.add(r.getString(1));
            }
        }
        return words;
    }

    public List<LogEntry> recent(int profileId) throws SQLException {
        List<LogEntry> log = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement s = Db.prepare(c, "SELECT typed, chosen, "
                     + "DATE_FORMAT(created_at, '%d %b %H:%i') FROM typo_log WHERE profile_id = ? "
                     + "ORDER BY id DESC LIMIT 20", profileId);
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                log.add(new LogEntry(r.getString(1), r.getString(2), r.getString(3)));
            }
        }
        return log;
    }

    public void reset(int profileId) throws SQLException {
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            Db.update(c, "DELETE FROM typo_log WHERE profile_id = ?", profileId);
            Db.update(c, "DELETE FROM confusion_stats WHERE profile_id = ?", profileId);
            c.commit();
        }
    }
}
