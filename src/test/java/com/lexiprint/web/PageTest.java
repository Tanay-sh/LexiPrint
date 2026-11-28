package com.lexiprint.web;

import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageTest {
    @Test
    void rowShowsTheMeaningForTheChosenPartOfSpeech() {
        WordEntry about = new WordEntry("about");
        about.getMeanings().add(new Meaning("adverb", "first"));
        about.getMeanings().add(new Meaning("preposition", "second"));
        assertEquals("second", Page.of(List.of(about), 1, 10, "preposition").words().get(0).definition());
        assertEquals("first", Page.of(List.of(about), 1, 10, null).words().get(0).definition());
        assertEquals("first", Page.of(List.of(about), 1, 10, "verb").words().get(0).definition());
    }
}
