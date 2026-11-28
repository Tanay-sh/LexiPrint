package com.lexiprint.web;

import com.lexiprint.exception.ValidationException;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

/** /api/words (browse, add) and /api/words/{word} (look up, update, delete). */
public class WordServlet extends ApiServlet {
    private final DictionaryService dictionary;

    public WordServlet(DictionaryService dictionary) {
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) {
        String word = pathWord(request);
        if (word != null) {
            return dictionary.get(word);
        }
        char letter = param(request, "letter", "a").toLowerCase().charAt(0);
        if (letter < 'a' || letter > 'z') {
            throw new ValidationException("letter must be a-z");
        }
        List<WordEntry> words = dictionary.byLetter(letter);
        DictionaryService.sort(words, param(request, "sort", "alpha"));
        return Page.of(words, intParam(request, "page", 1), intParam(request, "size", 20));
    }

    @Override
    protected Object post(HttpServletRequest request) throws Exception {
        return dictionary.add(body(request, WordEntry.class));
    }

    @Override
    protected Object put(HttpServletRequest request) throws Exception {
        return dictionary.update(requireWord(request), body(request, WordEntry.class));
    }

    @Override
    protected Object delete(HttpServletRequest request) throws Exception {
        String word = requireWord(request);
        dictionary.delete(word);
        return Map.of("deleted", word);
    }

    private static String requireWord(HttpServletRequest request) {
        String word = pathWord(request);
        if (word == null) {
            throw new ValidationException("Which word? Use /api/words/{word}");
        }
        return word;
    }
}
