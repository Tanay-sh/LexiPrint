package com.lexiprint.model;

import java.util.List;

/** One "Did you mean?" result. Lower score = better. "reasons" explains the score in words. */
public record Suggestion(String word, String definition, double score, List<String> reasons) { }
