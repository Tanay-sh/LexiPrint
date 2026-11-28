package com.lexiprint.web;

import com.lexiprint.exception.ValidationException;
import com.lexiprint.model.Suggestion;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import com.lexiprint.service.FingerprintService;
import com.lexiprint.service.SuggestionService;
import jakarta.servlet.http.HttpServletRequest;

import java.sql.SQLException;
import java.util.List;

/** /api/search?q=word&profile=1: the entry itself, or the top suggestions if it is not there. */
public class SearchServlet extends ApiServlet {
    private record Result(String query, WordEntry found, List<Suggestion> suggestions) { }

    private final DictionaryService dictionary;
    private final SuggestionService suggestions;

    private final FingerprintService fingerprints;

    public SearchServlet(DictionaryService dictionary, SuggestionService suggestions,
                         FingerprintService fingerprints) {
        this.fingerprints = fingerprints;
        this.dictionary = dictionary;
        this.suggestions = suggestions;
    }

    @Override
    protected Object get(HttpServletRequest request) throws SQLException {
        String query = DictionaryService.normalise(request.getParameter("q"));
        if (query.isEmpty() || query.length() > 64) {
            throw new ValidationException("Type 1 to 64 characters");
        }
        WordEntry found = dictionary.find(query);   // exact HashMap hit first
        if (found != null) {
            return new Result(query, found, List.of());
        }
        int profile = intParam(request, "profile", 0);   // 0 = no profile: no habits, no history
        return new Result(query, null, suggestions.suggest(query,
                fingerprints.habits(profile), fingerprints.pastChoices(profile, query)));
    }
}
