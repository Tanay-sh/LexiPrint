package com.lexiprint;

import com.lexiprint.algo.Keyboard;
import com.lexiprint.algo.Metaphone;
import com.lexiprint.algo.Soundex;
import com.lexiprint.algo.WeightedDistance;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.Step;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import com.lexiprint.service.SuggestionService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankingTest {
    private static double weighted(String typed, String intended) {
        return WeightedDistance.align(typed, intended, Map.of()).cost();
    }

    /** Words are given from most common to least common. */
    private static SuggestionService suggestionsOver(String... words) {
        List<WordEntry> entries = new ArrayList<>();
        for (int i = 0; i < words.length; i++) {
            WordEntry entry = new WordEntry(words[i]);
            entry.setFrequencyRank(i + 1);
            entry.getMeanings().add(new Meaning("noun", "meaning of " + words[i]));
            entries.add(entry);
        }
        DictionaryService dictionary = new DictionaryService(null);
        dictionary.load(entries);
        return new SuggestionService(dictionary);
    }

    private static String top(SuggestionService suggestions, String typed) {
        return suggestions.suggest(typed).get(0).word();
    }

    @Test
    void keyboardNeighbours() {
        assertTrue(Keyboard.areNeighbours('r', 't'));
        assertTrue(Keyboard.areNeighbours('a', 'z'));
        assertFalse(Keyboard.areNeighbours('b', 't'));
        assertFalse(Keyboard.areNeighbours('e', 'e'));
    }

    @Test
    void weightedDistancePrefersLikelyMistakes() {
        assertTrue(weighted("test", "rest") < weighted("test", "best"));
        assertTrue(weighted("leter", "letter") < weighted("leter", "lever"));
        assertEquals(0, weighted("same", "same"));
        assertEquals(0.4, weighted("untill", "until"), 1e-9);
    }

    @Test
    void recieveIsExactlyOneTransposition() {
        List<Step> mistakes = WeightedDistance.align("recieve", "receive", Map.of()).steps().stream()
                .filter(s -> s.kind() != Step.Kind.MATCH).toList();
        assertEquals(1, mistakes.size());
        assertEquals("TRANSPOSE:ie:ei", mistakes.get(0).key());
    }

    @Test
    void phoneticCodes() {
        Soundex soundex = new Soundex();
        Metaphone metaphone = new Metaphone();
        assertEquals("P532", soundex.encode("phonetic"));
        assertEquals("F532", soundex.encode("fonetik"));
        assertEquals("FNTK", metaphone.encode("phonetic"));
        assertEquals("FNTK", metaphone.encode("fonetik"));
        assertEquals("R163", soundex.encode("robert"));
        assertEquals("T522", soundex.encode("tymczak"));
        assertEquals("A261", soundex.encode("ashcraft"));
        assertEquals(metaphone.encode("night"), metaphone.encode("knight"));
        assertEquals(metaphone.encode("write"), metaphone.encode("right"));
    }

    @Test
    void pipelineRanking() {
        SuggestionService s = suggestionsOver("the", "to", "it", "or", "best", "rest", "friend", "because",
                "receive", "weird", "phonetic", "letter", "wired");
        assertEquals("the", top(s, "teh"));        // found by the swap probe
        assertEquals("to", top(s, "ot"));
        assertEquals("friend", top(s, "freind"));
        assertEquals("because", top(s, "becuase"));
        assertEquals("receive", top(s, "recieve"));
        assertEquals("letter", top(s, "leter"));
        assertEquals("weird", top(s, "wierd"));    // a tie with "wired", broken by frequency
        assertEquals("phonetic", top(s, "fonetik"));   // plain distance 3: only Metaphone finds it
    }
}
