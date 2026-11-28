package com.lexiprint.model;

import java.util.ArrayList;
import java.util.List;

/** One dictionary entry. Gson turns the fields straight into JSON and back. */
public class WordEntry {
    private int id;
    private String word;
    private String phonetic;
    private String audioUrl;
    private String audioCredit;
    private Integer frequencyRank;   // 1 = most common; null = unknown
    private List<Meaning> meanings = new ArrayList<>();
    private List<String> categories = new ArrayList<>();   // custom categories only
    private List<String> synonyms = new ArrayList<>();
    private List<String> antonyms = new ArrayList<>();

    public WordEntry() { }

    public WordEntry(String word) {
        this.word = word;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getWord() { return word; }
    public void setWord(String word) { this.word = word; }
    public String getPhonetic() { return phonetic; }
    public void setPhonetic(String phonetic) { this.phonetic = phonetic; }
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
    public String getAudioCredit() { return audioCredit; }
    public void setAudioCredit(String audioCredit) { this.audioCredit = audioCredit; }
    public Integer getFrequencyRank() { return frequencyRank; }
    public void setFrequencyRank(Integer frequencyRank) { this.frequencyRank = frequencyRank; }
    public List<Meaning> getMeanings() { return meanings; }
    public void setMeanings(List<Meaning> meanings) { this.meanings = meanings; }
    public List<String> getCategories() { return categories; }
    public void setCategories(List<String> categories) { this.categories = categories; }
    public List<String> getSynonyms() { return synonyms; }
    public void setSynonyms(List<String> synonyms) { this.synonyms = synonyms; }
    public List<String> getAntonyms() { return antonyms; }
    public void setAntonyms(List<String> antonyms) { this.antonyms = antonyms; }
}
