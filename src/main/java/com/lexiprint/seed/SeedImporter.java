package com.lexiprint.seed;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lexiprint.algo.MergeSort;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.model.Meaning;
import com.lexiprint.model.WordEntry;
import com.lexiprint.service.DictionaryService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Command-line tool, run once: fetches words from the Free Dictionary API and writes db/seed.sql.
 * Every answer is cached in data/cache, so a second run is instant and can resume after a crash.
 * The app itself never calls the API: the demo works offline.
 */
public class SeedImporter {
    private static final int TOTAL_WORDS = 300;
    private static final int SENSES_PER_PART_OF_SPEECH = 2;
    private static final int PARTS_PER_WORD = 3;
    private static final int RELATED_LIMIT = 6;
    private static final Path CACHE = Path.of("data/cache");

    /** A line of showcase_words.txt; the blank fields are empty strings. */
    private record Showcase(String partOfSpeech, String definition, String example, String category) { }

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final Pattern blocked;

    public SeedImporter(Pattern blocked) {
        this.blocked = blocked;
    }

    public static void main(String[] args) throws Exception {
        Map<String, Integer> ranks = readRanks(Path.of("data/ngsl_1.2_stats.csv"));

        // Showcase words first, then the most common NGSL words until we have enough.
        Map<String, Showcase> wanted = new LinkedHashMap<>();
        for (String line : lines(Path.of("data/showcase_words.txt"))) {
            String[] part = line.split("\\|", -1);
            wanted.put(part[0], part.length < 5 ? new Showcase("", "", "", "")
                    : new Showcase(part[1], part[2], part[3], part[4]));
        }

        SeedImporter importer = new SeedImporter(blockedPattern(lines(Path.of("data/blocked_stems.txt"))));
        Files.createDirectories(CACHE);
        List<WordEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Showcase> item : wanted.entrySet()) {
            importer.add(entries, item.getKey(), item.getValue(), ranks);
        }
        for (String word : ranks.keySet()) {
            if (entries.size() >= TOTAL_WORDS) {
                break;
            }
            if (!wanted.containsKey(word)) {
                importer.add(entries, word, new Showcase("", "", "", ""), ranks);
            }
        }
        MergeSort.sort(entries, Comparator.comparing(WordEntry::getWord));
        Files.write(Path.of("db/seed.sql"), toSql(entries), StandardCharsets.UTF_8);
        System.out.println("Wrote db/seed.sql with " + entries.size() + " words");
    }

    private void add(List<WordEntry> entries, String word, Showcase extra, Map<String, Integer> ranks)
            throws IOException, InterruptedException {
        WordEntry entry = new WordEntry(word);
        entry.setFrequencyRank(ranks.get(word));
        String json = fetch(word);
        if (json != null) {
            parse(entry, json);
        }
        if (!extra.definition().isEmpty()) {
            Meaning curated = new Meaning(extra.partOfSpeech(), extra.definition());
            curated.getExamples().add(extra.example());
            entry.getMeanings().add(0, curated);
        }
        if (!extra.category().isEmpty()) {
            entry.getCategories().add(extra.category());
        }
        try {
            DictionaryService.validate(entry);   // the same rules as the web form
            entries.add(entry);
            if (entries.size() % 25 == 0) {
                System.out.println(entries.size() + " words ready");
            }
        } catch (ValidationException e) {
            System.out.println("Skipped " + word + ": " + e.getMessage());
        }
    }

    /** Returns the JSON text, or null if the API has no such word or cannot be reached. */
    private String fetch(String word) throws IOException, InterruptedException {
        if (!word.matches("[a-z]+")) {
            return null;
        }
        Path file = CACHE.resolve(word + ".json");
        if (Files.exists(file)) {
            String cached = Files.readString(file, StandardCharsets.UTF_8);
            return cached.startsWith("[") ? cached : null;
        }
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("https://api.dictionaryapi.dev/api/v2/entries/en/" + word))
                .timeout(Duration.ofSeconds(20)).header("User-Agent", "Lexiprint-student-project").build();
        long wait = 5000;
        for (int attempt = 1; attempt <= 4; attempt++) {
            Thread.sleep(800);   // polite: stays under the limit of 450 requests per 5 minutes
            try {
                HttpResponse<String> response = client.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() == 200 || response.statusCode() == 404) {
                    Files.writeString(file, response.body(), StandardCharsets.UTF_8);
                    return response.statusCode() == 200 ? response.body() : null;
                }
                System.out.println(word + ": HTTP " + response.statusCode() + ", waiting");
            } catch (IOException e) {
                System.out.println(word + ": " + e.getMessage() + ", waiting");
            }
            Thread.sleep(wait);
            wait *= 3;   // exponential backoff: 5 s, 15 s, 45 s, 135 s
        }
        return null;
    }

    /** Fills the entry from the API's JSON. */
    public void parse(WordEntry entry, String json) {
        // A part of speech can appear in more than one block, so collect them by name.
        Map<String, List<Meaning>> byPart = new LinkedHashMap<>();
        List<String> synonyms = new ArrayList<>();
        List<String> antonyms = new ArrayList<>();
        for (JsonElement element : JsonParser.parseString(json).getAsJsonArray()) {
            JsonObject result = element.getAsJsonObject();
            readPronunciation(entry, result);
            for (JsonElement m : result.getAsJsonArray("meanings")) {
                JsonObject block = m.getAsJsonObject();
                String part = block.get("partOfSpeech").getAsString();
                if (!DictionaryService.PARTS_OF_SPEECH.contains(part)) {
                    continue;
                }
                boolean dropped = false;
                for (JsonElement d : block.getAsJsonArray("definitions")) {
                    JsonObject sense = d.getAsJsonObject();
                    String definition = text(sense, "definition");
                    String example = text(sense, "example");
                    if (isBlocked(definition) || isBlocked(example)) {
                        dropped = true;
                        continue;
                    }
                    if (definition.isEmpty() || definition.endsWith(":") || definition.startsWith("(heading")) {
                        continue;
                    }
                    Meaning meaning = new Meaning(part, definition);
                    if (!example.isEmpty()) {
                        meaning.getExamples().add(example);
                    }
                    byPart.computeIfAbsent(part, key -> new ArrayList<>()).add(meaning);
                }
                // If a sense was dropped, this block's word lists may be about that sense too.
                if (!dropped) {
                    collect(synonyms, block.getAsJsonArray("synonyms"), entry.getWord());
                    collect(antonyms, block.getAsJsonArray("antonyms"), entry.getWord());
                }
            }
        }
        // Within a part of speech, senses with an example are usually the everyday ones.
        Comparator<Meaning> withExampleFirst = Comparator.comparingInt(m -> m.getExamples().isEmpty() ? 1 : 0);
        List<List<Meaning>> groups = new ArrayList<>(byPart.values());
        for (List<Meaning> group : groups) {
            MergeSort.sort(group, withExampleFirst);
        }
        // The part of speech with the most senses is usually the main use ("have" the verb, not the noun).
        Comparator<List<Meaning>> mostSensesFirst = (a, b) -> b.size() - a.size();
        MergeSort.sort(groups, mostSensesFirst.thenComparing(group -> group.get(0), withExampleFirst));
        for (int g = 0; g < Math.min(PARTS_PER_WORD, groups.size()); g++) {
            List<Meaning> group = groups.get(g);
            entry.getMeanings().addAll(group.subList(0, Math.min(SENSES_PER_PART_OF_SPEECH, group.size())));
        }
        entry.setSynonyms(synonyms);
        entry.setAntonyms(antonyms);
    }

    private static void readPronunciation(WordEntry entry, JsonObject result) {
        if (!result.has("phonetics")) {
            return;
        }
        for (JsonElement element : result.getAsJsonArray("phonetics")) {
            JsonObject sound = element.getAsJsonObject();
            String ipa = text(sound, "text");
            if (entry.getPhonetic() == null && !ipa.isEmpty() && ipa.length() <= 128) {
                entry.setPhonetic(ipa);
            }
            String audio = text(sound, "audio");
            if (entry.getAudioUrl() == null && audio.startsWith("https://") && audio.length() <= 255) {
                // Keep the audio only if we can credit it.
                if (sound.has("license") && sound.has("sourceUrl")) {
                    String credit = text(sound.getAsJsonObject("license"), "name") + ", " + text(sound, "sourceUrl");
                    if (credit.length() <= 255) {
                        entry.setAudioUrl(audio);
                        entry.setAudioCredit(credit);
                    }
                }
            }
        }
    }

    private void collect(List<String> into, JsonArray words, String self) {
        if (words == null) {
            return;
        }
        for (JsonElement element : words) {
            String word = element.getAsString().toLowerCase();
            if (into.size() < RELATED_LIMIT && word.length() <= 64 && word.matches("[a-z]+([ -][a-z]+)*")
                    && !word.equals(self) && !into.contains(word) && !isBlocked(word)) {
                into.add(word);
            }
        }
    }

    private static String text(JsonObject object, String name) {
        // Squash line breaks so that every SQL statement stays on one line.
        return object.has(name) ? object.get(name).getAsString().replaceAll("\\s+", " ").strip() : "";
    }

    public static Pattern blockedPattern(List<String> stems) {
        // \b = start of a word, so the stem "anal" matches it but not "canal".
        // "analy" is excluded so that "analyse" and "analysis" survive.
        return Pattern.compile("(?i)\\b(?!analy|analog|cocktail|dickens|peacock)(" + String.join("|", stems) + ")");
    }

    private boolean isBlocked(String text) {
        return blocked.matcher(text).find();
    }

    public static List<String> lines(Path file) throws IOException {
        List<String> result = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isBlank() && !line.startsWith("#")) {
                result.add(line.strip());
            }
        }
        return result;
    }

    /** Reads "Lemma,SFI Rank,..." into word -> rank, keeping the file's order (most common first). */
    private static Map<String, Integer> readRanks(Path file) throws IOException {
        Map<String, Integer> ranks = new LinkedHashMap<>();
        List<String> rows = lines(file);
        for (int i = 1; i < rows.size(); i++) {   // row 0 is the header
            String[] cell = rows.get(i).split(",");
            ranks.putIfAbsent(cell[0].toLowerCase(), Integer.parseInt(cell[1].strip()));
        }
        return ranks;
    }

    private static String quote(String text) {
        return text == null ? "NULL" : "'" + text.replace("\\", "\\\\").replace("'", "''") + "'";
    }

    private static List<String> toSql(List<WordEntry> entries) {
        List<String> sql = new ArrayList<>(List.of("/*!40101 SET NAMES utf8mb4 */;",
                "-- Generated by SeedImporter. Run after schema.sql.",
                "-- Word list and ranks: NGSL 1.2 (Browne, Culligan & Phillips), CC BY-SA 4.0.",
                "-- Definitions: Free Dictionary API, text from Wiktionary contributors, CC BY-SA.",
                "-- Audio links: Wikimedia Commons, licence per file (see words.audio_credit).",
                "-- Showcase words also have hand-written definitions and examples.",
                "USE lexiprint;"));
        for (WordEntry e : entries) {
            sql.add("INSERT INTO words (word, phonetic, audio_url, audio_credit, frequency_rank) VALUES ("
                    + quote(e.getWord()) + ", " + quote(e.getPhonetic()) + ", " + quote(e.getAudioUrl()) + ", "
                    + quote(e.getAudioCredit()) + ", " + e.getFrequencyRank() + ");");
            sql.add("SET @w = LAST_INSERT_ID();");
            for (Meaning m : e.getMeanings()) {
                sql.add("INSERT INTO meanings (word_id, part_of_speech, definition) VALUES (@w, "
                        + quote(m.getPartOfSpeech()) + ", " + quote(m.getDefinition()) + ");");
                if (!m.getExamples().isEmpty()) {
                    sql.add("SET @m = LAST_INSERT_ID();");
                    for (String example : m.getExamples()) {
                        sql.add("INSERT INTO examples (meaning_id, sentence) VALUES (@m, " + quote(example) + ");");
                    }
                }
            }
            for (String category : e.getCategories()) {
                sql.add("INSERT IGNORE INTO categories (name) VALUES (" + quote(category) + ");");
                sql.add("INSERT INTO word_categories SELECT @w, id FROM categories WHERE name = "
                        + quote(category) + ";");
            }
            for (String word : e.getSynonyms()) {
                sql.add("INSERT INTO word_relations VALUES (@w, " + quote(word) + ", 'synonym');");
            }
            for (String word : e.getAntonyms()) {
                sql.add("INSERT INTO word_relations VALUES (@w, " + quote(word) + ", 'antonym');");
            }
        }
        return sql;
    }
}
