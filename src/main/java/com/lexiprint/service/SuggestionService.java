package com.lexiprint.service;

import com.lexiprint.algo.Costs;
import com.lexiprint.algo.Keyboard;
import com.lexiprint.algo.MergeSort;
import com.lexiprint.algo.Metaphone;
import com.lexiprint.algo.PhoneticEncoder;
import com.lexiprint.algo.WeightedDistance;
import com.lexiprint.model.Step;
import com.lexiprint.model.Suggestion;
import com.lexiprint.model.WordEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The "Did you mean?" pipeline: stage 1 recalls candidates, stage 2 ranks them. */
public class SuggestionService {
    private static final int LIMIT = 5;

    private final DictionaryService dictionary;
    private final PhoneticEncoder metaphone = new Metaphone();

    public SuggestionService(DictionaryService dictionary) {
        this.dictionary = dictionary;
    }

    /** Without a profile. */
    public List<Suggestion> suggest(String typed) {
        return suggest(typed, Map.of(), Set.of());
    }

    /**
     * habits: this profile's mistake counts (see Step.key).
     * pastChoices: words this profile chose before for exactly this typo.
     */
    public List<Suggestion> suggest(String typed, Map<String, Integer> habits, Set<String> pastChoices) {
        List<WordEntry> candidates = dictionary.candidates(typed, pastChoices);
        // They arrive common-first; the stable merge sort keeps that order for equal scores.
        String typedSound = metaphone.encode(typed);

        List<Suggestion> ranked = new ArrayList<>();
        for (WordEntry entry : candidates) {
            String word = entry.getWord();
            WeightedDistance.Alignment alignment = WeightedDistance.align(typed, word, habits);
            boolean soundsAlike = !typedSound.isEmpty() && typedSound.equals(metaphone.encode(word));
            boolean chosenBefore = pastChoices.contains(word);
            if (alignment.cost() > Costs.MAX_DISTANCE && !soundsAlike && !chosenBefore) {
                continue;
            }
            double score = alignment.cost()
                    - (soundsAlike ? Costs.PHONETIC_BONUS : 0)
                    - (chosenBefore ? Costs.HISTORY_BONUS : 0);
            score = Math.round(score * 1000) / 1000.0;   // so that tiny floating-point errors cannot break ties
            String definition = entry.getMeanings().isEmpty() ? "Click to look up the meaning."
                    : entry.getMeanings().get(0).getDefinition();
            ranked.add(new Suggestion(word, definition, score,
                    reasons(alignment, soundsAlike, chosenBefore)));
        }
        MergeSort.sort(ranked, Comparator.comparingDouble(Suggestion::score));
        return new ArrayList<>(ranked.subList(0, Math.min(LIMIT, ranked.size())));
    }

    private static List<String> reasons(WeightedDistance.Alignment alignment, boolean soundsAlike,
                                        boolean chosenBefore) {
        List<String> reasons = new ArrayList<>();
        for (Step step : alignment.steps()) {
            if (step.kind() != Step.Kind.MATCH) {
                String habit = step.habit() > 0 ? ", your habit x" + step.habit() : "";
                reasons.add(String.format(Locale.ROOT, "%s +%.2f%s", describe(step), step.cost(), habit));
            }
        }
        if (soundsAlike) {
            reasons.add("sounds alike -" + Costs.PHONETIC_BONUS);
        }
        if (chosenBefore) {
            reasons.add("you chose it before -" + Costs.HISTORY_BONUS);
        }
        return reasons;
    }

    private static String describe(Step step) {
        return switch (step.kind()) {
            case MATCH -> "match";
            case SUB -> step.typed() + "→" + step.intended()
                    + (step.typed().length() == 1 && Keyboard.areNeighbours(
                    step.typed().charAt(0), step.intended().charAt(0)) ? " (neighbouring keys)" : " (wrong letter)");
            case TRANSPOSE -> "swapped " + step.typed() + "→" + step.intended();
            case MISSING -> "missing '" + step.intended() + "'";
            case EXTRA -> "extra '" + step.typed() + "'";
            case MISSING_DOUBLE -> "missing double '" + step.intended() + "'";
            case EXTRA_DOUBLE -> "extra double '" + step.typed() + "'";
        };
    }
}
