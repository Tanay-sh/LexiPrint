package com.lexiprint.algo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Prefix tree: one node per letter, and words with the same start share a path.
 * Walking to a prefix costs O(length of prefix), however many words are stored.
 */
public class Trie {
    private static class Node {
        // A TreeMap keeps the letters in order, so results come out A-Z.
        private final Map<Character, Node> children = new TreeMap<>();
        private boolean isWord;
    }

    private final Node root = new Node();

    public void insert(String word) {
        Node node = root;
        for (int i = 0; i < word.length(); i++) {
            node = node.children.computeIfAbsent(word.charAt(i), letter -> new Node());
        }
        node.isWord = true;
    }

    public void remove(String word) {
        remove(root, word, 0);
    }

    /** Returns true if this node is now useless, so the parent can cut it off. */
    private boolean remove(Node node, String word, int index) {
        if (index == word.length()) {
            node.isWord = false;
        } else {
            char letter = word.charAt(index);
            Node child = node.children.get(letter);
            if (child != null && remove(child, word, index + 1)) {
                node.children.remove(letter);
            }
        }
        return !node.isWord && node.children.isEmpty();
    }

    /** Every stored word that starts with the prefix, in A-Z order. */
    public List<String> startingWith(String prefix) {
        List<String> result = new ArrayList<>();
        Node node = root;
        for (int i = 0; i < prefix.length(); i++) {
            node = node.children.get(prefix.charAt(i));
            if (node == null) {
                return result;
            }
        }
        collect(node, new StringBuilder(prefix), result);
        return result;
    }

    /** Depth-first walk; "path" always spells the way from the root to this node. */
    private void collect(Node node, StringBuilder path, List<String> result) {
        if (node.isWord) {
            result.add(path.toString());
        }
        for (Map.Entry<Character, Node> child : node.children.entrySet()) {
            path.append(child.getKey().charValue());
            collect(child.getValue(), path, result);
            path.deleteCharAt(path.length() - 1);
        }
    }
}
