package com.lexiprint.dao;

import com.lexiprint.algo.Metaphone;
import com.lexiprint.algo.PhoneticEncoder;
import com.lexiprint.algo.Soundex;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WordDao {
    private final Db db;

    public WordDao(Db db) {
        this.db = db;
    }

    /** Loads everything with one query per table (not one query per word). */
    public List<WordEntry> loadAll() throws SQLException {
        Map<Integer, WordEntry> words = new LinkedHashMap<>();
        Map<Integer, Meaning> meanings = new HashMap<>();
        try (Connection c = db.connect()) {
            try (PreparedStatement s = Db.prepare(c, "SELECT * FROM words ORDER BY id");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    WordEntry entry = new WordEntry(r.getString("word"));
                    entry.setId(r.getInt("id"));
                    entry.setPhonetic(r.getString("phonetic"));
                    entry.setAudioUrl(r.getString("audio_url"));
                    entry.setAudioCredit(r.getString("audio_credit"));
                    entry.setFrequencyRank((Integer) r.getObject("frequency_rank"));
                    words.put(entry.getId(), entry);
                }
            }
            try (PreparedStatement s = Db.prepare(c, "SELECT * FROM meanings ORDER BY id");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    Meaning meaning = new Meaning(r.getString("part_of_speech"), r.getString("definition"));
                    meanings.put(r.getInt("id"), meaning);
                    words.get(r.getInt("word_id")).getMeanings().add(meaning);
                }
            }
            try (PreparedStatement s = Db.prepare(c, "SELECT * FROM examples ORDER BY id");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    meanings.get(r.getInt("meaning_id")).getExamples().add(r.getString("sentence"));
                }
            }
            try (PreparedStatement s = Db.prepare(c, "SELECT wc.word_id, cat.name FROM word_categories wc "
                    + "JOIN categories cat ON cat.id = wc.category_id ORDER BY cat.name");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    words.get(r.getInt("word_id")).getCategories().add(r.getString("name"));
                }
            }
            try (PreparedStatement s = Db.prepare(c, "SELECT * FROM word_relations ORDER BY related_word");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    WordEntry entry = words.get(r.getInt("word_id"));
                    boolean synonym = r.getString("relation").equals("synonym");
                    (synonym ? entry.getSynonyms() : entry.getAntonyms()).add(r.getString("related_word"));
                }
            }
        }
        return new ArrayList<>(words.values());
    }

    public void insert(WordEntry entry) throws SQLException {
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);   // all rows or none; closing without commit rolls back
            int id = Db.insert(c, "INSERT INTO words (word, phonetic, audio_url, audio_credit, frequency_rank) "
                            + "VALUES (?, ?, ?, ?, ?)", entry.getWord(), entry.getPhonetic(),
                    entry.getAudioUrl(), entry.getAudioCredit(), entry.getFrequencyRank());
            entry.setId(id);
            insertChildren(c, entry);
            saveSoundCodes(c, id, entry.getWord());
            c.commit();
        }
    }

    /** Fills the two indexed code columns for every word (used after loading a seed file). */
    public void saveAllSoundCodes() throws SQLException {
        List<WordEntry> words = loadAll();
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            for (WordEntry entry : words) {
                saveSoundCodes(c, entry.getId(), entry.getWord());
            }
            c.commit();
        }
    }

    private void saveSoundCodes(Connection c, int id, String word) throws SQLException {
        PhoneticEncoder soundex = new Soundex();
        PhoneticEncoder metaphone = new Metaphone();
        Db.update(c, "UPDATE words SET soundex_code = ?, metaphone_code = ? WHERE id = ?",
                soundex.encode(word), metaphone.encode(word), id);
    }

    /** Keeps the same words.id, so favourites survive an edit. */
    public void update(WordEntry entry) throws SQLException {
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            Db.update(c, "UPDATE words SET word = ?, phonetic = ?, audio_url = ?, audio_credit = ?, "
                            + "frequency_rank = ? WHERE id = ?", entry.getWord(), entry.getPhonetic(),
                    entry.getAudioUrl(), entry.getAudioCredit(), entry.getFrequencyRank(), entry.getId());
            // Examples disappear with their meanings (ON DELETE CASCADE).
            Db.update(c, "DELETE FROM meanings WHERE word_id = ?", entry.getId());
            Db.update(c, "DELETE FROM word_categories WHERE word_id = ?", entry.getId());
            Db.update(c, "DELETE FROM word_relations WHERE word_id = ?", entry.getId());
            insertChildren(c, entry);
            saveSoundCodes(c, entry.getId(), entry.getWord());
            c.commit();
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection c = db.connect()) {
            Db.update(c, "DELETE FROM words WHERE id = ?", id);
        }
    }

    private void insertChildren(Connection c, WordEntry entry) throws SQLException {
        for (Meaning meaning : entry.getMeanings()) {
            int meaningId = Db.insert(c, "INSERT INTO meanings (word_id, part_of_speech, definition) VALUES (?, ?, ?)",
                    entry.getId(), meaning.getPartOfSpeech(), meaning.getDefinition());
            for (String sentence : meaning.getExamples()) {
                Db.update(c, "INSERT INTO examples (meaning_id, sentence) VALUES (?, ?)", meaningId, sentence);
            }
        }
        for (String category : entry.getCategories()) {
            Db.update(c, "INSERT IGNORE INTO categories (name) VALUES (?)", category);
            Db.update(c, "INSERT INTO word_categories (word_id, category_id) "
                    + "SELECT ?, id FROM categories WHERE name = ?", entry.getId(), category);
        }
        for (String synonym : entry.getSynonyms()) {
            Db.update(c, "INSERT INTO word_relations VALUES (?, ?, 'synonym')", entry.getId(), synonym);
        }
        for (String antonym : entry.getAntonyms()) {
            Db.update(c, "INSERT INTO word_relations VALUES (?, ?, 'antonym')", entry.getId(), antonym);
        }
    }
}
