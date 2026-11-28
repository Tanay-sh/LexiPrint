package com.lexiprint.algo;

/** Which keys touch each other on a QWERTY keyboard, worked out from the three letter rows. */
public final class Keyboard {
    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    // On a real keyboard each row starts a bit further right (measured in key widths).
    private static final double[] SHIFT = {0.0, 0.25, 0.75};
    private static final boolean[][] NEIGHBOURS = build();

    private Keyboard() { }

    private static boolean[][] build() {
        boolean[][] table = new boolean[26][26];
        for (int rowA = 0; rowA < ROWS.length; rowA++) {
            for (int a = 0; a < ROWS[rowA].length(); a++) {
                for (int rowB = 0; rowB < ROWS.length; rowB++) {
                    for (int b = 0; b < ROWS[rowB].length(); b++) {
                        int rowGap = Math.abs(rowA - rowB);
                        double sideGap = Math.abs((a + SHIFT[rowA]) - (b + SHIFT[rowB]));
                        // Side by side in one row, or overlapping keys in rows that touch.
                        boolean touching = (rowGap == 0 && sideGap == 1) || (rowGap == 1 && sideGap < 1);
                        if (touching) {
                            table[ROWS[rowA].charAt(a) - 'a'][ROWS[rowB].charAt(b) - 'a'] = true;
                        }
                    }
                }
            }
        }
        return table;
    }

    public static boolean areNeighbours(char a, char b) {
        return a >= 'a' && a <= 'z' && b >= 'a' && b <= 'z' && NEIGHBOURS[a - 'a'][b - 'a'];
    }
}
