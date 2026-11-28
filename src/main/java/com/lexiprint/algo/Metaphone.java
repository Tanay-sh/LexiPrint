package com.lexiprint.algo;

/**
 * Lawrence Philips' Metaphone (1990), slightly simplified. It follows English spelling rules,
 * so it knows that PH sounds like F and that the K in "knife" is silent.
 * In the code, X stands for the "sh" sound and 0 (zero) for the "th" sound.
 */
public class Metaphone implements PhoneticEncoder {

    @Override
    public String encode(String word) {
        String w = PhoneticEncoder.lettersOnly(word);
        // Rules for the start of a word.
        if (w.startsWith("AE") || w.startsWith("GN") || w.startsWith("KN")
                || w.startsWith("PN") || w.startsWith("WR")) {
            w = w.substring(1);                 // first letter is silent
        } else if (w.startsWith("WH")) {
            w = "W" + w.substring(2);
        } else if (w.startsWith("X")) {
            w = "S" + w.substring(1);
        }

        StringBuilder code = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            char prev = at(w, i - 1);
            char next = at(w, i + 1);
            char after = at(w, i + 2);
            if (c == prev && c != 'C') {
                continue;                       // double letters sound once
            }
            switch (c) {
                case 'A', 'E', 'I', 'O', 'U' -> {
                    if (i == 0) {
                        code.append(c);         // vowels only count at the start
                    }
                }
                case 'B' -> {
                    if (!(prev == 'M' && next == 0)) {
                        code.append('B');       // silent in "lamb"
                    }
                }
                case 'C' -> {
                    if (next == 'H') {
                        code.append(prev == 'S' ? 'K' : 'X');      // school / church
                        i++;
                    } else if (next == 'I' && after == 'A') {
                        code.append('X');
                    } else if (isFrontVowel(next)) {
                        if (prev != 'S') {
                            code.append('S');   // silent in "science"
                        }
                    } else {
                        code.append('K');
                    }
                }
                case 'D' -> {
                    if (next == 'G' && isFrontVowel(after)) {
                        code.append('J');       // "edge"
                        i++;
                    } else {
                        code.append('T');
                    }
                }
                case 'G' -> {
                    if (next == 'H' && !isVowel(after)) {
                        i++;                    // silent in "night"
                    } else if (next == 'N' && (after == 0 || w.startsWith("NED", i + 1))) {
                        continue;               // silent in "sign", "signed"
                    } else {
                        code.append(isFrontVowel(next) ? 'J' : 'K');
                    }
                }
                case 'H' -> {
                    // Heard only before a vowel, and not as part of CH, SH, PH, TH or GH.
                    if (isVowel(next) && "CSPTG".indexOf(prev) < 0) {
                        code.append('H');
                    }
                }
                case 'K' -> {
                    if (prev != 'C') {
                        code.append('K');
                    }
                }
                case 'P' -> {
                    if (next == 'H') {
                        code.append('F');
                        i++;
                    } else {
                        code.append('P');
                    }
                }
                case 'Q' -> code.append('K');
                case 'S' -> {
                    if (next == 'H') {
                        code.append('X');
                        i++;
                    } else {
                        code.append(next == 'I' && (after == 'O' || after == 'A') ? 'X' : 'S');
                    }
                }
                case 'T' -> {
                    if (next == 'H') {
                        code.append('0');
                        i++;
                    } else if (next == 'I' && (after == 'O' || after == 'A')) {
                        code.append('X');       // "nation"
                    } else if (!(next == 'C' && after == 'H')) {
                        code.append('T');       // silent in "match"
                    }
                }
                case 'V' -> code.append('F');
                case 'W', 'Y' -> {
                    if (isVowel(next)) {
                        code.append(c);
                    }
                }
                case 'X' -> code.append("KS");
                case 'Z' -> code.append('S');
                default -> code.append(c);      // F J L M N R
            }
        }
        return code.length() > 64 ? code.substring(0, 64) : code.toString();
    }

    private static char at(String word, int i) {
        return i >= 0 && i < word.length() ? word.charAt(i) : 0;
    }

    private static boolean isVowel(char c) {
        return "AEIOU".indexOf(c) >= 0;
    }

    /** E, I and Y make C and G soft. */
    private static boolean isFrontVowel(char c) {
        return c == 'E' || c == 'I' || c == 'Y';
    }
}
