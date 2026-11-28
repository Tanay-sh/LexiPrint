package com.lexiprint.web;

import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/** /api/prefix?q=re: autocomplete from the Trie. */
public class PrefixServlet extends ApiServlet {
    private final DictionaryService dictionary;

    public PrefixServlet(DictionaryService dictionary) {
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) {
        String prefix = param(request, "q", "");
        return prefix.isEmpty() ? List.of() : dictionary.complete(prefix, 8);
    }
}
