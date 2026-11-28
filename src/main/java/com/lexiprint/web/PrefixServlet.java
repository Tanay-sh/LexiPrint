package com.lexiprint.web;

import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/** /api/prefix?q=re&limit=10&sort=alpha: Trie prefix search. Defaults suit autocomplete. */
public class PrefixServlet extends ApiServlet {
    private final DictionaryService dictionary;

    public PrefixServlet(DictionaryService dictionary) {
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) {
        String prefix = param(request, "q", "");
        int limit = Math.max(1, Math.min(intParam(request, "limit", 8), 50));
        return prefix.isEmpty() ? List.of() : dictionary.complete(prefix, limit, param(request, "sort", "freq"));
    }
}
