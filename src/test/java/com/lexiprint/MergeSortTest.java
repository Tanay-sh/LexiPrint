package com.lexiprint;

import com.lexiprint.algo.MergeSort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MergeSortTest {
    @Test
    void matchesTheLibrarySortOnRandomLists() {
        Random random = new Random(1);
        for (int size = 0; size < 60; size++) {
            List<Integer> actual = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                actual.add(random.nextInt(20));
            }
            List<Integer> expected = new ArrayList<>(actual);
            Collections.sort(expected);
            MergeSort.sort(actual, Comparator.naturalOrder());
            assertEquals(expected, actual);
        }
    }

    @Test
    void isStable() {
        List<String> words = new ArrayList<>(List.of("bb", "a", "cc", "d"));
        MergeSort.sort(words, Comparator.comparingInt(String::length));
        assertEquals(List.of("a", "d", "bb", "cc"), words);
    }
}
