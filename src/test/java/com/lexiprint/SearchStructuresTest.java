package com.lexiprint;

import com.lexiprint.algo.BKTree;
import com.lexiprint.algo.Levenshtein;
import com.lexiprint.algo.Trie;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchStructuresTest {
    @Test
    void levenshteinKnownValues() {
        assertEquals(3, Levenshtein.distance("kitten", "sitting"));
        assertEquals(0, Levenshtein.distance("same", "same"));
        assertEquals(4, Levenshtein.distance("", "word"));
        assertEquals(2, Levenshtein.distance("teh", "the"));   // a swap costs 2 here
    }

    @Test
    void trieFindsPrefixesAndForgetsRemovedWords() {
        Trie trie = new Trie();
        for (String word : List.of("car", "cart", "cat", "dog")) {
            trie.insert(word);
        }
        assertEquals(List.of("car", "cart", "cat"), trie.startingWith("ca"));
        trie.remove("car");
        assertEquals(List.of("cart", "cat"), trie.startingWith("ca"));
        assertEquals(List.of(), trie.startingWith("x"));
    }

    @Test
    void bkTreeMatchesBruteForceOn200RandomMisspellingsEvenAfterDeletes() throws IOException {
        List<String> words = new ArrayList<>();
        for (String row : Files.readAllLines(Path.of("data/ngsl_1.2_stats.csv"), StandardCharsets.UTF_8)) {
            words.add(row.split(",")[0].toLowerCase());
        }
        BKTree tree = new BKTree();
        Set<String> alive = new HashSet<>(words);
        for (String word : words) {
            tree.add(word);
        }
        Random random = new Random(42);
        // Delete enough words to force at least one rebuild, then add a few back.
        for (int i = 0; i < words.size(); i += 6) {
            tree.remove(words.get(i));
            alive.remove(words.get(i));
        }
        for (int i = 0; i < words.size(); i += 60) {
            tree.add(words.get(i));
            alive.add(words.get(i));
        }
        for (int test = 0; test < 200; test++) {
            StringBuilder typo = new StringBuilder(words.get(random.nextInt(words.size())));
            for (int edit = 0; edit <= random.nextInt(2); edit++) {
                int at = random.nextInt(typo.length());
                typo.setCharAt(at, (char) ('a' + random.nextInt(26)));
            }
            int radius = 1 + random.nextInt(2);
            Set<String> expected = new HashSet<>();
            for (String word : alive) {
                if (Levenshtein.distance(typo.toString(), word) <= radius) {
                    expected.add(word);
                }
            }
            assertEquals(expected, new HashSet<>(tree.search(typo.toString(), radius)), typo.toString());
        }
    }
}
