package com.lexiprint.web;

import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;

import java.util.ArrayList;
import java.util.List;

/** One page of a word list: just enough of each word to draw a list row. */
public record Page(List<Row> words, int page, int pages, int total) {
    public record Row(String word, String partOfSpeech, String definition) { }

    public static Page of(List<WordEntry> all, int page, int size) {
        return of(all, page, size, null);
    }

    /** partOfSpeech: show each word's meaning of this kind; null means its first meaning. */
    public static Page of(List<WordEntry> all, int page, int size, String partOfSpeech) {
        size = Math.max(1, Math.min(size, 100));
        int pages = Math.max(1, (all.size() + size - 1) / size);   // divide, rounding up
        page = Math.max(1, Math.min(page, pages));
        List<Row> rows = new ArrayList<>();
        for (int i = (page - 1) * size; i < Math.min(page * size, all.size()); i++) {
            WordEntry entry = all.get(i);
            Meaning shown = meaningFor(entry, partOfSpeech);
            rows.add(new Row(entry.getWord(), shown.getPartOfSpeech(), shown.getDefinition()));
        }
        return new Page(rows, page, pages, all.size());
    }

    /** The first meaning with this part of speech, or simply the first meaning if there is none. */
    private static Meaning meaningFor(WordEntry entry, String partOfSpeech) {
        for (Meaning meaning : entry.getMeanings()) {
            if (meaning.getPartOfSpeech().equals(partOfSpeech)) {
                return meaning;
            }
        }
        return entry.getMeanings().get(0);
    }
}
