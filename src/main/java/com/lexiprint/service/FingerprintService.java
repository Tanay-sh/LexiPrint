package com.lexiprint.service;

import com.lexiprint.algo.Costs;
import com.lexiprint.algo.WeightedDistance;
import com.lexiprint.dao.TypoDao;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.exception.WordNotFoundException;
import com.lexiprint.model.Step;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Typo Fingerprint: learns which mistakes a profile makes. */
public class FingerprintService {
    public record Habit(String sentence, int count, double baseCost, double yourCost) { }
    public record Fingerprint(String formula, List<Habit> habits, List<TypoDao.LogEntry> history) { }

    private final TypoDao typos;
    private final DictionaryService dictionary;

    public FingerprintService(TypoDao typos, DictionaryService dictionary) {
        this.typos = typos;
        this.dictionary = dictionary;
    }

    /**
     * The mistakes that turn the intended word into what was typed. Uses NO habits on purpose:
     * if learned (cheaper) costs chose the alignment, the learning would feed on itself.
     */
    public static List<Step> mistakes(String typed, String intended) {
        List<Step> mistakes = new ArrayList<>();
        for (Step step : WeightedDistance.align(typed, intended, Map.of()).steps()) {
            if (step.kind() != Step.Kind.MATCH) {
                mistakes.add(step);
            }
        }
        return mistakes;
    }

    /** Called when the user clicks a suggestion. */
    public void record(int profileId, String typed, String chosen) throws SQLException {
        typed = DictionaryService.normalise(typed);
        if (typed.length() > 64 || !typed.matches("[a-z]+([ '-][a-z]+)*")) {
            throw new ValidationException("Only spellings made of letters are recorded");
        }
        if (dictionary.isKnown(typed)) {
            throw new ValidationException("'" + typed + "' is a real word, not a typo");
        }
        String word = DictionaryService.normalise(chosen);
        if (!dictionary.isKnown(word)) {   // it may not be in MySQL yet
            throw new WordNotFoundException("'" + word + "' is not a known word");
        }
        typos.log(profileId, typed, word, mistakes(typed, word));
    }

    /** Mistake key -> how many times, in the form WeightedDistance expects. */
    public Map<String, Integer> habits(int profileId) throws SQLException {
        Map<String, Integer> habits = new HashMap<>();
        for (TypoDao.Stat stat : typos.stats(profileId)) {
            habits.put(Step.key(stat.kind(), stat.typed(), stat.intended()), stat.count());
        }
        return habits;
    }

    public Set<String> pastChoices(int profileId, String typed) throws SQLException {
        return typos.pastChoices(profileId, typed);
    }

    public Fingerprint view(int profileId) throws SQLException {
        List<Habit> habits = new ArrayList<>();
        for (TypoDao.Stat stat : typos.stats(profileId)) {
            double base = WeightedDistance.baseCost(stat.kind(), stat.typed(), stat.intended());
            habits.add(new Habit(sentence(stat), stat.count(), base, Costs.personal(base, stat.count())));
        }
        return new Fingerprint(Costs.FORMULA, habits, typos.recent(profileId));
    }

    public void reset(int profileId) throws SQLException {
        typos.reset(profileId);
    }

    private static String sentence(TypoDao.Stat stat) {
        String typed = "'" + stat.typed() + "'";
        String intended = "'" + stat.intended() + "'";
        return switch (stat.kind()) {
            case MATCH -> "";
            case SUB -> "You type " + typed + " instead of " + intended;
            case TRANSPOSE -> "You type " + typed + " for " + intended;
            case MISSING -> "You leave out " + intended;
            case EXTRA -> "You add an extra " + typed;
            case MISSING_DOUBLE -> "You type one " + intended + " where there should be two";
            case EXTRA_DOUBLE -> "You double " + typed + " by mistake";
        };
    }
}
