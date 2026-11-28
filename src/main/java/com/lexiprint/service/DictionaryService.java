package com.lexiprint.service;

import com.lexiprint.algo.BKTree;
import com.lexiprint.algo.MergeSort;
import com.lexiprint.algo.Metaphone;
import com.lexiprint.algo.PhoneticEncoder;
import com.lexiprint.algo.Soundex;
import com.lexiprint.algo.Trie;
import com.lexiprint.dao.WordDao;
import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.exception.WordNotFoundException;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.TreeMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.regex.Pattern;

/**
 * Keeps MySQL (the source of truth) and the in-memory indexes in step.
 * Servlets run on many threads, so reads share a lock and writes take it alone.
 */
public class DictionaryService {
    private static final Pattern WORD = Pattern.compile("[a-z]+([ '-][a-z]+)*");
    public static final Set<String> PARTS_OF_SPEECH = Set.of("noun", "verb", "adjective", "adverb",
            "pronoun", "preposition", "conjunction", "interjection", "determiner", "numeral",
            "article", "exclamation", "proper noun");

    private final WordDao dao;   // null in unit tests, which never write
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, WordEntry> exact = new HashMap<>();      // O(1) exact lookup
    private final TreeMap<String, WordEntry> sorted = new TreeMap<>(); // A-Z browsing
    private final Trie trie = new Trie();                              // prefix search
    private final BKTree fuzzy = new BKTree();                         // "within distance r"
    private final PhoneticEncoder soundex = new Soundex();
    private final PhoneticEncoder metaphone = new Metaphone();
    // Sound code -> every word with that code.
    private final Map<String, Set<String>> soundexBuckets = new HashMap<>();
    private final Map<String, Set<String>> metaphoneBuckets = new HashMap<>();

    public DictionaryService(WordDao dao) {
        this.dao = dao;
    }

    public void load(List<WordEntry> entries) {
        lock.writeLock().lock();
        try {
            for (WordEntry entry : entries) {
                index(entry);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    // index() and unindex() are the only places that touch the indexes.
    private void index(WordEntry entry) {
        exact.put(entry.getWord(), entry);
        sorted.put(entry.getWord(), entry);
        trie.insert(entry.getWord());
        fuzzy.add(entry.getWord());
        addToBucket(soundexBuckets, soundex.encode(entry.getWord()), entry.getWord());
        addToBucket(metaphoneBuckets, metaphone.encode(entry.getWord()), entry.getWord());
    }

    private void unindex(WordEntry entry) {
        exact.remove(entry.getWord());
        sorted.remove(entry.getWord());
        trie.remove(entry.getWord());
        fuzzy.remove(entry.getWord());
        removeFromBucket(soundexBuckets, soundex.encode(entry.getWord()), entry.getWord());
        removeFromBucket(metaphoneBuckets, metaphone.encode(entry.getWord()), entry.getWord());
    }

    private static void addToBucket(Map<String, Set<String>> buckets, String code, String word) {
        buckets.computeIfAbsent(code, key -> new TreeSet<>()).add(word);
    }

    private static void removeFromBucket(Map<String, Set<String>> buckets, String code, String word) {
        Set<String> bucket = buckets.get(code);
        if (bucket != null) {
            bucket.remove(word);
        }
    }

    /** Words in the same Soundex or Metaphone bucket as this spelling. */
    public List<String> soundsLike(String word, boolean useMetaphone) {
        String code = (useMetaphone ? metaphone : soundex).encode(word);
        lock.readLock().lock();
        try {
            Map<String, Set<String>> buckets = useMetaphone ? metaphoneBuckets : soundexBuckets;
            return new ArrayList<>(buckets.getOrDefault(code, Set.of()));
        } finally {
            lock.readLock().unlock();
        }
    }

    public static String normalise(String word) {
        return word == null ? "" : word.trim().toLowerCase(Locale.ROOT);
    }

    /** Returns the entry or null. Case-insensitive. */
    public WordEntry find(String word) {
        lock.readLock().lock();
        try {
            return exact.get(normalise(word));
        } finally {
            lock.readLock().unlock();
        }
    }

    public WordEntry get(String word) {
        WordEntry entry = find(word);
        if (entry == null) {
            throw new WordNotFoundException("'" + normalise(word) + "' is not in the dictionary");
        }
        return entry;
    }

    public int size() {
        lock.readLock().lock();
        try {
            return exact.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /** All words starting with this letter, in A-Z order (a TreeMap range view). */
    public List<WordEntry> byLetter(char letter) {
        lock.readLock().lock();
        try {
            // From "c" (included) to "d" (excluded) is every word that starts with c.
            return new ArrayList<>(sorted.subMap(String.valueOf(letter), String.valueOf((char) (letter + 1))).values());
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Words that start with the prefix. order: "alpha" or "freq" (most common first). */
    public List<String> complete(String prefix, int limit, String order) {
        List<WordEntry> matches = new ArrayList<>();
        lock.readLock().lock();
        try {
            for (String word : trie.startingWith(normalise(prefix))) {
                matches.add(exact.get(word));
            }
        } finally {
            lock.readLock().unlock();
        }
        sort(matches, order);
        List<String> words = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, matches.size()); i++) {
            words.add(matches.get(i).getWord());
        }
        return words;
    }

    /**
     * Stage 1, recall: every word that could be what the user meant. Ranking happens later.
     * pastChoices = words this profile chose before for exactly this typo.
     */
    public List<WordEntry> candidates(String typed, Set<String> pastChoices) {
        lock.readLock().lock();
        try {
            // Short words get radius 1: at radius 2 almost every short word would match.
            Set<String> found = new HashSet<>(fuzzy.search(typed, typed.length() <= 4 ? 1 : 2));
            addSwaps(typed, found);
            found.addAll(metaphoneBuckets.getOrDefault(metaphone.encode(typed), Set.of()));
            for (String word : pastChoices) {
                if (exact.containsKey(word)) {   // it may have been deleted since
                    found.add(word);
                }
            }
            List<WordEntry> entries = new ArrayList<>();
            for (String word : found) {
                entries.add(exact.get(word));
            }
            return entries;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Plain Levenshtein counts a swap ("teh" for "the") as 2 edits, so radius 1 would miss it.
     * Trying each neighbouring swap costs only n-1 HashMap lookups.
     */
    private void addSwaps(String typed, Set<String> found) {
        for (int i = 0; i + 1 < typed.length(); i++) {
            char[] letters = typed.toCharArray();
            letters[i] = typed.charAt(i + 1);
            letters[i + 1] = typed.charAt(i);
            String swapped = new String(letters);
            if (exact.containsKey(swapped)) {
                found.add(swapped);
            }
        }
    }

    /** Sorts with a Comparator chain and our own merge sort. */
    public static void sort(List<WordEntry> entries, String by) {
        Comparator<WordEntry> alphabetical = Comparator.comparing(WordEntry::getWord);
        Comparator<WordEntry> order = alphabetical;
        if ("freq".equals(by)) {
            Comparator<Integer> unknownLast = Comparator.nullsLast(Comparator.naturalOrder());
            order = Comparator.comparing(WordEntry::getFrequencyRank, unknownLast).thenComparing(alphabetical);
        } else if ("length".equals(by)) {
            Comparator<WordEntry> length = Comparator.comparingInt(e -> e.getWord().length());
            order = length.thenComparing(alphabetical);
        }
        MergeSort.sort(entries, order);
    }

    public WordEntry add(WordEntry entry) throws SQLException {
        validate(entry);
        lock.writeLock().lock();
        try {
            if (exact.containsKey(entry.getWord())) {
                throw new DuplicateWordException("'" + entry.getWord() + "' already exists");
            }
            dao.insert(entry);   // database first: if SQL fails, the indexes stay untouched
            index(entry);
            return entry;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public WordEntry update(String oldWord, WordEntry entry) throws SQLException {
        validate(entry);
        lock.writeLock().lock();
        try {
            WordEntry old = get(oldWord);
            if (!old.getWord().equals(entry.getWord()) && exact.containsKey(entry.getWord())) {
                throw new DuplicateWordException("'" + entry.getWord() + "' already exists");
            }
            entry.setId(old.getId());
            dao.update(entry);
            unindex(old);
            index(entry);
            return entry;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void delete(String word) throws SQLException {
        lock.writeLock().lock();
        try {
            WordEntry old = get(word);
            dao.delete(old.getId());
            unindex(old);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Checks and cleans an entry that came from the browser. */
    public static void validate(WordEntry entry) {
        entry.setWord(normalise(entry.getWord()));
        if (entry.getWord().length() > 64 || !WORD.matcher(entry.getWord()).matches()) {
            throw new ValidationException("A word may use letters a-z, with single spaces, hyphens or apostrophes inside");
        }
        entry.setPhonetic(optional(entry.getPhonetic(), 128, "Pronunciation"));
        entry.setAudioUrl(optional(entry.getAudioUrl(), 255, "Audio URL"));
        entry.setAudioCredit(optional(entry.getAudioCredit(), 255, "Audio credit"));
        if (entry.getAudioUrl() != null && !entry.getAudioUrl().startsWith("https://")) {
            throw new ValidationException("Audio URL must start with https://");
        }
        if (entry.getFrequencyRank() != null && entry.getFrequencyRank() < 1) {
            throw new ValidationException("Frequency rank must be 1 or more");
        }
        if (entry.getMeanings() == null || entry.getMeanings().isEmpty()) {
            throw new ValidationException("Add at least one meaning");
        }
        for (Meaning meaning : entry.getMeanings()) {
            if (meaning == null) {
                throw new ValidationException("Empty meaning");
            }
            meaning.setPartOfSpeech(normalise(meaning.getPartOfSpeech()));
            if (!PARTS_OF_SPEECH.contains(meaning.getPartOfSpeech())) {
                throw new ValidationException("Unknown part of speech: " + meaning.getPartOfSpeech());
            }
            String definition = optional(meaning.getDefinition(), 2000, "Definition");
            if (definition == null) {
                throw new ValidationException("A definition cannot be empty");
            }
            meaning.setDefinition(definition);
            meaning.setExamples(clean(meaning.getExamples(), 1000, false));
        }
        entry.setCategories(clean(entry.getCategories(), 40, true));
        for (String category : entry.getCategories()) {
            validateCategoryName(category);
        }
        entry.setSynonyms(clean(entry.getSynonyms(), 64, true));
        entry.setAntonyms(clean(entry.getAntonyms(), 64, true));
    }

    public static String validateCategoryName(String name) {
        String clean = normalise(name);
        if (clean.isEmpty() || clean.length() > 40) {
            throw new ValidationException("A category name needs 1 to 40 characters");
        }
        if (PARTS_OF_SPEECH.contains(clean)) {
            throw new DuplicateWordException("'" + clean + "' is already a part-of-speech category");
        }
        return clean;
    }

    private static String optional(String text, int max, String field) {
        if (text == null || text.isBlank()) {
            return null;
        }
        if (text.strip().length() > max) {
            throw new ValidationException(field + " is too long (max " + max + ")");
        }
        return text.strip();
    }

    /** Trims, and drops blanks and duplicates (a LinkedHashSet keeps the order). */
    private static List<String> clean(List<String> items, int max, boolean lowerCase) {
        Set<String> result = new LinkedHashSet<>();
        if (items != null) {
            for (String item : items) {
                String text = optional(item, max, "List item");
                if (text != null) {
                    result.add(lowerCase ? text.toLowerCase(Locale.ROOT) : text);
                }
            }
        }
        return new ArrayList<>(result);
    }
}
