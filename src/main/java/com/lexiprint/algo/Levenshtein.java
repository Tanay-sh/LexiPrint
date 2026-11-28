package com.lexiprint.algo;

/**
 * Plain edit distance: the fewest single-letter inserts, deletes and substitutions.
 * It is a true metric (symmetric, and d(a,c) &lt;= d(a,b) + d(b,c)), which the BK-tree needs.
 * O(m*n) time and space.
 */
public class Levenshtein {

    public static int distance(String a, String b) {
        // table[i][j] = distance between the first i letters of a and the first j letters of b
        int[][] table = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            table[i][0] = i;   // delete all i letters
        }
        for (int j = 0; j <= b.length(); j++) {
            table[0][j] = j;   // insert all j letters
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int change = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int substitute = table[i - 1][j - 1] + change;
                int delete = table[i - 1][j] + 1;
                int insert = table[i][j - 1] + 1;
                table[i][j] = Math.min(substitute, Math.min(delete, insert));
            }
        }
        return table[a.length()][b.length()];
    }
}
