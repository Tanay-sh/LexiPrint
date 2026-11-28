package com.lexiprint.algo;

/** American Soundex: the first letter, then three digits for the following consonant sounds. */
public class Soundex implements PhoneticEncoder {
    // Digit for each letter A-Z. '0' = vowel (and Y). '-' = H and W, which are ignored completely.
    private static final String DIGITS = "0123012-02245501262301-202";

    @Override
    public String encode(String word) {
        String letters = PhoneticEncoder.lettersOnly(word);
        if (letters.isEmpty()) {
            return "";
        }
        StringBuilder code = new StringBuilder().append(letters.charAt(0));
        char last = DIGITS.charAt(letters.charAt(0) - 'A');
        for (int i = 1; i < letters.length() && code.length() < 4; i++) {
            char digit = DIGITS.charAt(letters.charAt(i) - 'A');
            if (digit == '-') {
                continue;   // H and W do not separate two equal digits
            }
            if (digit != '0' && digit != last) {
                code.append(digit);
            }
            last = digit;   // a vowel resets this, so the same digit can appear again after it
        }
        while (code.length() < 4) {
            code.append('0');
        }
        return code.toString();
    }
}
