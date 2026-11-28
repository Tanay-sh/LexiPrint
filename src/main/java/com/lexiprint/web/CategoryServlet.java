package com.lexiprint.web;

import com.lexiprint.dao.CategoryDao;
import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CategoryServlet extends ApiServlet {
    private record NewCategory(String name) { }

    private final CategoryDao categories;
    private final DictionaryService dictionary;

    public CategoryServlet(CategoryDao categories, DictionaryService dictionary) {
        this.categories = categories;
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) throws Exception {
        String name = param(request, "name", null);
        if (name == null) {
            return Map.of("partsOfSpeech", categories.partsOfSpeech(), "custom", categories.custom());
        }
        name = DictionaryService.normalise(name);
        List<WordEntry> words = new ArrayList<>();
        boolean isPartOfSpeech = DictionaryService.PARTS_OF_SPEECH.contains(name);
        for (String word : categories.words(name, isPartOfSpeech)) {
            WordEntry entry = dictionary.find(word);
            if (entry != null) {
                words.add(entry);
            }
        }
        DictionaryService.sort(words, param(request, "sort", "alpha"));
        return Page.of(words, intParam(request, "page", 1), intParam(request, "size", 20),
                isPartOfSpeech ? name : null);
    }

    @Override
    protected Object post(HttpServletRequest request) throws Exception {
        String name = DictionaryService.validateCategoryName(body(request, NewCategory.class).name());
        if (categories.exists(name)) {
            throw new DuplicateWordException("Category '" + name + "' already exists");
        }
        categories.create(name);
        return Map.of("name", name);
    }
}
