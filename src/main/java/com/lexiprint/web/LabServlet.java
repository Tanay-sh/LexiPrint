package com.lexiprint.web;

import com.lexiprint.algo.Metaphone;
import com.lexiprint.algo.PhoneticEncoder;
import com.lexiprint.algo.Soundex;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/** /api/lab?q=fonetik&other=phonetic: sound codes of two spellings, and the words in q's buckets. */
public class LabServlet extends ApiServlet {
    private record Codes(String text, String soundex, String metaphone) { }
    private record Result(Codes word, Codes other, List<String> soundexWords, List<String> metaphoneWords) { }

    private final DictionaryService dictionary;
    private final PhoneticEncoder soundex = new Soundex();
    private final PhoneticEncoder metaphone = new Metaphone();

    public LabServlet(DictionaryService dictionary) {
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) {
        String word = spelling(request, "q");
        return new Result(codes(word), codes(spelling(request, "other")),
                dictionary.soundsLike(word, false), dictionary.soundsLike(word, true));
    }

    private Codes codes(String text) {
        return new Codes(text, soundex.encode(text), metaphone.encode(text));
    }

    private static String spelling(HttpServletRequest request, String name) {
        String text = DictionaryService.normalise(request.getParameter(name));
        if (text.isEmpty() || text.length() > 64) {
            throw new ValidationException("Type 1 to 64 characters");
        }
        return text;
    }
}
