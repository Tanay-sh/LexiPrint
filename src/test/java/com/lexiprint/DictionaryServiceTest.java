package com.lexiprint;

import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DictionaryServiceTest {
    private static WordEntry entry(String word) {
        WordEntry entry = new WordEntry(word);
        entry.getMeanings().add(new Meaning("noun", "something"));
        return entry;
    }

    @Test
    void validationNormalisesAndRejects() {
        WordEntry good = entry("  Ice-Cream ");
        DictionaryService.validate(good);
        assertEquals("ice-cream", good.getWord());
        for (String bad : new String[] {"", "abc1", "café", "-a", "a  b"}) {
            assertThrows(ValidationException.class, () -> DictionaryService.validate(entry(bad)), bad);
        }
        assertThrows(ValidationException.class, () -> DictionaryService.validate(new WordEntry("empty")));
        assertThrows(DuplicateWordException.class, () -> DictionaryService.validateCategoryName("Noun"));
    }

    @Test
    void lookupAndBrowse() {
        DictionaryService dictionary = new DictionaryService(null);
        dictionary.load(new ArrayList<>(List.of(entry("cat"), entry("car"), entry("dog"))));
        assertEquals("cat", dictionary.get("  CAT ").getWord());
        assertEquals(List.of("car", "cat"),
                dictionary.byLetter('c').stream().map(WordEntry::getWord).toList());
    }
}
