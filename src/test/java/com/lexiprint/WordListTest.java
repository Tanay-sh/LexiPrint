package com.lexiprint;

import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import com.lexiprint.service.SuggestionService;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WordListTest {
    private static WordEntry stored(String word) {
        WordEntry entry = new WordEntry(word);
        entry.getMeanings().add(new Meaning("noun", word));
        return entry;
    }

    @Test
    void bigListGivesSpellingsAndStoredWordsWinTies() throws IOException {
        DictionaryService dictionary = new DictionaryService(null);
        dictionary.load(new ArrayList<>(List.of(stored("weird"), stored("wired"))));
        dictionary.loadWordList(Files.readAllLines(Path.of("data/enable1.txt"), StandardCharsets.UTF_8),
                Pattern.compile("\\bzzz"));
        SuggestionService suggestions = new SuggestionService(dictionary);

        assertEquals("perspicacious", suggestions.suggest("perspacaious").get(0).word());
        assertEquals("definitely", suggestions.suggest("definately").get(0).word());
        assertEquals("weird", suggestions.suggest("wierd").get(0).word());

        assertTrue(dictionary.isKnown("perspicacious"));
        assertFalse(dictionary.isKnown("definately"));
        assertEquals(null, dictionary.find("perspicacious"));          // not stored in MySQL
        List<String> starting = dictionary.complete("w", 5, "alpha");   // stored words always get a place
        assertTrue(starting.containsAll(List.of("weird", "wired")));
        assertEquals(5, starting.size());
        assertEquals("wired", dictionary.complete("wire", 3, "freq").get(0));   // stored word first
    }
}
