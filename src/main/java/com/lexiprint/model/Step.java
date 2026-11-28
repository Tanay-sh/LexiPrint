package com.lexiprint.model;

/**
 * One move of the alignment from what was typed to the intended word.
 * For example kind TRANSPOSE, typed "ie", intended "ei". "habit" is how often the profile made it.
 */
public record Step(Kind kind, String typed, String intended, double cost, int habit) {

    public enum Kind { MATCH, SUB, TRANSPOSE, MISSING, EXTRA, MISSING_DOUBLE, EXTRA_DOUBLE }

    /** The key under which confusion counts are stored. */
    public static String key(Kind kind, String typed, String intended) {
        return kind + ":" + typed + ":" + intended;
    }

    public String key() {
        return key(kind, typed, intended);
    }
}
