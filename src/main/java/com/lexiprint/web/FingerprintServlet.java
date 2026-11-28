package com.lexiprint.web;

import com.lexiprint.dao.ProfileDao;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.service.FingerprintService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

/** /api/fingerprint?profile=1: GET shows it, POST logs a clicked suggestion, DELETE resets it. */
public class FingerprintServlet extends ApiServlet {
    private record Click(String typed, String chosen) { }

    private final FingerprintService fingerprints;
    private final ProfileDao profiles;

    public FingerprintServlet(FingerprintService fingerprints, ProfileDao profiles) {
        this.fingerprints = fingerprints;
        this.profiles = profiles;
    }

    @Override
    protected Object get(HttpServletRequest request) throws Exception {
        return fingerprints.view(profile(request));
    }

    @Override
    protected Object post(HttpServletRequest request) throws Exception {
        Click click = body(request, Click.class);
        fingerprints.record(profile(request), click.typed(), click.chosen());
        return Map.of("logged", true);
    }

    @Override
    protected Object delete(HttpServletRequest request) throws Exception {
        int profile = profile(request);
        fingerprints.reset(profile);
        return fingerprints.view(profile);
    }

    private int profile(HttpServletRequest request) throws Exception {
        int id = intParam(request, "profile", 0);
        if (!profiles.exists(id)) {
            throw new ValidationException("Pick a profile first");
        }
        return id;
    }
}
