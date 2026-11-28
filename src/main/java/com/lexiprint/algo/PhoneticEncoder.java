package com.lexiprint.algo;

/** Turns a word into a code for how it sounds. Words with equal codes sound alike. */
public interface PhoneticEncoder {
    String encode(String word);

    /** Upper-case letters only: spaces, hyphens and apostrophes make no sound. */
    static String lettersOnly(String word) {
        StringBuilder letters = new StringBuilder();
        for (char c : word.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                letters.append(c);
            }
        }
        return letters.toString();
    }
}
