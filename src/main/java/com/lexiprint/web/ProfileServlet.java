package com.lexiprint.web;

import com.lexiprint.dao.ProfileDao;
import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;

public class ProfileServlet extends ApiServlet {
    private record NewProfile(String name) { }

    private final ProfileDao profiles;

    public ProfileServlet(ProfileDao profiles) {
        this.profiles = profiles;
    }

    @Override
    protected Object get(HttpServletRequest request) throws Exception {
        return profiles.all();
    }

    @Override
    protected Object post(HttpServletRequest request) throws Exception {
        String name = body(request, NewProfile.class).name();
        name = name == null ? "" : name.strip();
        if (name.isEmpty() || name.length() > 40) {
            throw new ValidationException("A profile name needs 1 to 40 characters");
        }
        if (profiles.nameTaken(name)) {
            throw new DuplicateWordException("Profile '" + name + "' already exists");
        }
        return profiles.create(name);
    }
}
