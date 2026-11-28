package com.lexiprint.web;

import com.lexiprint.model.WordEntry;

import java.util.ArrayList;
import java.util.List;

/** One page of a word list: just enough of each word to draw a list row. */
public record Page(List<Row> words, int page, int pages, int total) {
    public record Row(String word, String partOfSpeech, String definition) { }

    public static Page of(List<WordEntry> all, int page, int size) {
        size = Math.max(1, Math.min(size, 100));
        int pages = Math.max(1, (all.size() + size - 1) / size);   // divide, rounding up
        page = Math.max(1, Math.min(page, pages));
        List<Row> rows = new ArrayList<>();
        for (int i = (page - 1) * size; i < Math.min(page * size, all.size()); i++) {
            WordEntry entry = all.get(i);
            rows.add(new Row(entry.getWord(), entry.getMeanings().get(0).getPartOfSpeech(),
                    entry.getMeanings().get(0).getDefinition()));
        }
        return new Page(rows, page, pages, all.size());
    }
}
