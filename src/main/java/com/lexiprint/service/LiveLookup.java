package com.lexiprint.service;

import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.model.WordEntry;
import com.lexiprint.seed.SeedImporter;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Fetches the meaning of a word from the Free Dictionary API and saves it in MySQL. */
public class LiveLookup {
    private static final int TIMEOUT_SECONDS = 3;

    private final DictionaryService dictionary;
    private final SeedImporter parser;   // the same JSON reading and content filter as the seed
    private final HttpClient client = HttpClient.newHttpClient();

    public LiveLookup(DictionaryService dictionary, SeedImporter parser) {
        this.dictionary = dictionary;
        this.parser = parser;
    }

    /** Returns the saved entry, or null if no meaning could be fetched (offline, slow, unknown). */
    public WordEntry fetchAndSave(String word) throws SQLException {
        if (!word.matches("[a-z]+")) {   // only plain letters ever go into the URL
            return null;
        }
        String json = download("https://api.dictionaryapi.dev/api/v2/entries/en/" + word);
        if (json == null) {
            return null;
        }
        WordEntry entry = new WordEntry(word);
        try {
            parser.parse(entry, json);
            return dictionary.add(entry);   // validates, writes MySQL, updates the indexes
        } catch (DuplicateWordException e) {
            return dictionary.find(word);   // another request saved it a moment ago
        } catch (ValidationException e) {
            return null;                    // no usable meaning
        } catch (RuntimeException e) {
            System.out.println("Unreadable API answer for " + word + ": " + e);
            return null;
        }
    }

    private String download(String address) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(address))
                .header("User-Agent", "Lexiprint-student-project").build();
        CompletableFuture<HttpResponse<String>> answer = client.sendAsync(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            // One limit for everything: connecting, waiting and downloading.
            HttpResponse<String> response = answer.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return response.statusCode() == 200 ? response.body() : null;
        } catch (TimeoutException e) {
            answer.cancel(true);
            return null;
        } catch (ExecutionException e) {
            return null;                    // no internet
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
