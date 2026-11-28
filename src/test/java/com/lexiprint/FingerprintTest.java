package com.lexiprint;

import com.lexiprint.algo.Costs;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.Step;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import com.lexiprint.service.FingerprintService;
import com.lexiprint.service.SuggestionService;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FingerprintTest {
    @Test
    void personalCostFallsWithEveryRepeatButHasAFloor() {
        assertEquals(1.0, Costs.personal(1.0, 0), 1e-9);
        for (int times = 1; times < 20; times++) {
            assertTrue(Costs.personal(1.0, times) <= Costs.personal(1.0, times - 1));
        }
        assertEquals(0.25, Costs.personal(1.0, 1000), 1e-9);
        assertEquals(0.16, Costs.personal(Costs.TRANSPOSE, 3), 1e-9);
    }

    /** Reads the demo SQL, recomputes the counts from its typo_log rows and compares. */
    @Test
    void demoStatsMatchDemoHistoryAndTheTwoProfilesDisagree() throws IOException {
        String sql = Files.readString(Path.of("db/demo_profiles.sql"), StandardCharsets.UTF_8);
        Map<String, Integer> recomputed = new HashMap<>();
        Matcher log = Pattern.compile("\\((\\d), '(\\w+)', '(\\w+)'\\);").matcher(sql);
        while (log.find()) {
            for (Step mistake : FingerprintService.mistakes(log.group(2), log.group(3))) {
                recomputed.merge(log.group(1) + " " + mistake.key(), 1, Integer::sum);
            }
        }
        Map<String, Integer> stored = new HashMap<>();
        Map<String, Integer> asha = new HashMap<>();
        Map<String, Integer> ben = new HashMap<>();
        Matcher stat = Pattern.compile("\\((\\d), '([A-Z_]+)', '(\\w*)', '(\\w*)', (\\d+)\\);").matcher(sql);
        while (stat.find()) {
            String key = Step.key(Step.Kind.valueOf(stat.group(2)), stat.group(3), stat.group(4));
            int count = Integer.parseInt(stat.group(5));
            stored.put(stat.group(1) + " " + key, count);
            (stat.group(1).equals("1") ? asha : ben).put(key, count);
        }
        assertEquals(recomputed, stored);

        List<WordEntry> entries = new ArrayList<>();
        for (String word : List.of("weird", "wired", "wire", "wild")) {
            WordEntry entry = new WordEntry(word);
            entry.getMeanings().add(new Meaning("noun", word));
            entries.add(entry);
        }
        DictionaryService dictionary = new DictionaryService(null);
        dictionary.load(entries);
        SuggestionService suggestions = new SuggestionService(dictionary);
        assertEquals("weird", suggestions.suggest("wierd", asha, Set.of()).get(0).word());
        assertEquals("wired", suggestions.suggest("wierd", ben, Set.of()).get(0).word());
        // A word chosen before for this exact typo jumps to the top.
        assertEquals("wild", suggestions.suggest("wierd", asha, Set.of("wild")).get(0).word());
    }
}
