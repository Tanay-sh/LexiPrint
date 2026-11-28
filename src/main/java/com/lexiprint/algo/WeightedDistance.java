package com.lexiprint.algo;

import com.lexiprint.model.Step;
import com.lexiprint.model.Step.Kind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Weighted Damerau-Levenshtein, "optimal string alignment" version.
 * It is directional (typed to intended) and NOT a metric, so it only ranks; it never goes in the BK-tree.
 * O(m*n) time and space.
 */
public final class WeightedDistance {

    /** The total cost and the moves that produce it. */
    public record Alignment(double cost, List<Step> steps) { }

    private WeightedDistance() { }

    /** habits: how often this profile made each mistake (empty for the plain, non-personal version). */
    public static Alignment align(String typed, String intended, Map<String, Integer> habits) {
        int m = typed.length();
        int n = intended.length();
        double[][] cost = new double[m + 1][n + 1];
        Step[][] move = new Step[m + 1][n + 1];   // the last move on the cheapest way into each cell

        for (int i = 0; i <= m; i++) {
            for (int j = 0; j <= n; j++) {
                if (i == 0 && j == 0) {
                    continue;
                }
                cost[i][j] = Double.MAX_VALUE;
                if (i > 0 && j > 0) {   // diagonal: match or substitute
                    char a = typed.charAt(i - 1);
                    char b = intended.charAt(j - 1);
                    Step step = a == b ? new Step(Kind.MATCH, "" + a, "" + b, 0, 0)
                            : step(Kind.SUB, "" + a, "" + b, habits);
                    offer(cost, move, i, j, cost[i - 1][j - 1], step);
                }
                // The last two letters are the same pair the other way round.
                if (i > 1 && j > 1 && typed.charAt(i - 1) != typed.charAt(i - 2)
                        && typed.charAt(i - 1) == intended.charAt(j - 2)
                        && typed.charAt(i - 2) == intended.charAt(j - 1)) {
                    offer(cost, move, i, j, cost[i - 2][j - 2], step(Kind.TRANSPOSE,
                            typed.substring(i - 2, i), intended.substring(j - 2, j), habits));
                }
                if (j > 0) {   // the intended word has a letter that was not typed
                    boolean doubled = j > 1 && intended.charAt(j - 1) == intended.charAt(j - 2);
                    offer(cost, move, i, j, cost[i][j - 1], step(doubled ? Kind.MISSING_DOUBLE : Kind.MISSING,
                            "", "" + intended.charAt(j - 1), habits));
                }
                if (i > 0) {   // a letter was typed that does not belong
                    boolean doubled = i > 1 && typed.charAt(i - 1) == typed.charAt(i - 2);
                    offer(cost, move, i, j, cost[i - 1][j], step(doubled ? Kind.EXTRA_DOUBLE : Kind.EXTRA,
                            "" + typed.charAt(i - 1), "", habits));
                }
            }
        }
        return new Alignment(cost[m][n], backtrace(move, m, n));
    }

    /** The cost of a mistake for somebody with no history. */
    public static double baseCost(Kind kind, String typed, String intended) {
        return switch (kind) {
            case MATCH -> 0;
            case SUB -> Keyboard.areNeighbours(typed.charAt(0), intended.charAt(0))
                    ? Costs.NEIGHBOUR_KEY : Costs.SUBSTITUTE;
            case TRANSPOSE -> Costs.TRANSPOSE;
            case MISSING -> Costs.MISSING;
            case EXTRA -> Costs.EXTRA;
            case MISSING_DOUBLE, EXTRA_DOUBLE -> Costs.DOUBLE_SLIP;
        };
    }

    private static Step step(Kind kind, String typed, String intended, Map<String, Integer> habits) {
        double base = baseCost(kind, typed, intended);
        int times = habits.getOrDefault(Step.key(kind, typed, intended), 0);
        return new Step(kind, typed, intended, Costs.personal(base, times), times);
    }

    /** Keeps this move if it is the cheapest way into cell (i, j) so far. */
    private static void offer(double[][] cost, Step[][] move, int i, int j, double before, Step step) {
        if (before + step.cost() < cost[i][j]) {
            cost[i][j] = before + step.cost();
            move[i][j] = step;
        }
    }

    /** Walks from the bottom-right corner back to the start, collecting the moves. */
    private static List<Step> backtrace(Step[][] move, int i, int j) {
        List<Step> steps = new ArrayList<>();
        while (i > 0 || j > 0) {
            Step step = move[i][j];
            steps.add(step);
            i -= step.typed().length();      // each move used up this many typed letters...
            j -= step.intended().length();   // ...and this many intended letters
        }
        Collections.reverse(steps);
        return steps;
    }
}
