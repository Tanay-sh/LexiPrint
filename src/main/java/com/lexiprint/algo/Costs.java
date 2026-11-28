package com.lexiprint.algo;

/** Every tunable number in the ranking lives here. */
public final class Costs {
    public static final double SUBSTITUTE = 1.0;
    public static final double NEIGHBOUR_KEY = 0.5;   // substitution of a key next to the right one
    public static final double TRANSPOSE = 0.4;       // two letters swapped
    public static final double MISSING = 1.0;         // a letter was left out
    public static final double EXTRA = 1.0;           // a letter too many
    public static final double DOUBLE_SLIP = 0.4;     // "leter" for "letter", or "untill" for "until"

    public static final double PHONETIC_BONUS = 0.3;  // same Metaphone code
    public static final double HISTORY_BONUS = 3.0;   // chosen before for this exact typo; beats MAX_DISTANCE + PHONETIC_BONUS
    public static final double MAX_DISTANCE = 2.0;    // weaker candidates are dropped

    public static final double HABIT_RATE = 0.5;
    public static final double HABIT_FLOOR = 0.25;    // a habit never makes a mistake cheaper than 25%

    public static final String FORMULA = "your cost = base cost x max(" + HABIT_FLOOR
            + ", 1 / (1 + " + HABIT_RATE + " x times you made this mistake))";

    private Costs() { }

    /** Cheaper the more often this profile made the mistake, but never below the floor. */
    public static double personal(double base, int timesMade) {
        return base * Math.max(HABIT_FLOOR, 1 / (1 + HABIT_RATE * timesMade));
    }
}
