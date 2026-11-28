package com.lexiprint.web;

import com.lexiprint.dao.ProfileDao;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.service.DictionaryService;
import jakarta.servlet.http.HttpServletRequest;

/** /api/favorites?profile=1&word=apple. Every method answers with the new list. */
public class FavoriteServlet extends ApiServlet {
    private final ProfileDao profiles;
    private final DictionaryService dictionary;

    public FavoriteServlet(ProfileDao profiles, DictionaryService dictionary) {
        this.profiles = profiles;
        this.dictionary = dictionary;
    }

    @Override
    protected Object get(HttpServletRequest request) throws Exception {
        return profiles.favorites(profile(request));
    }

    @Override
    protected Object put(HttpServletRequest request) throws Exception {
        int profile = profile(request);
        profiles.addFavorite(profile, dictionary.get(param(request, "word", "")).getId());
        return profiles.favorites(profile);
    }

    @Override
    protected Object delete(HttpServletRequest request) throws Exception {
        int profile = profile(request);
        profiles.removeFavorite(profile, dictionary.get(param(request, "word", "")).getId());
        return profiles.favorites(profile);
    }

    private int profile(HttpServletRequest request) throws Exception {
        int id = intParam(request, "profile", 0);
        if (!profiles.exists(id)) {
            throw new ValidationException("Pick a profile first");
        }
        return id;
    }
}
