package com.lexiprint.algo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Burkhard-Keller tree for "all words within distance r".
 * Under each node, the child with key k holds only words at distance k from that node.
 * By the triangle inequality, a match can only be under keys d-r to d+r
 * (d = distance from the query to the node), so every other branch is skipped.
 * This is only safe with a true metric: plain Levenshtein.
 */
public class BKTree {
    private static class Node {
        private final String word;
        private final Map<Integer, Node> children = new HashMap<>();

        Node(String word) {
            this.word = word;
        }
    }

    private Node root;
    private int nodes;
    // Removing a node would orphan its subtree (their positions depend on it), so we only mark it.
    private final Set<String> deleted = new HashSet<>();

    public void add(String word) {
        deleted.remove(word);   // adding a deleted word again just unmarks it
        if (root == null) {
            root = new Node(word);
            nodes = 1;
            return;
        }
        Node node = root;
        while (true) {
            int distance = Levenshtein.distance(word, node.word);
            if (distance == 0) {
                return;   // already in the tree
            }
            Node child = node.children.get(distance);
            if (child == null) {
                node.children.put(distance, new Node(word));
                nodes++;
                return;
            }
            node = child;
        }
    }

    public void remove(String word) {
        deleted.add(word);
        if (deleted.size() * 10 > nodes) {   // more than 10% dead weight: rebuild
            rebuild();
        }
    }

    private void rebuild() {
        List<String> alive = new ArrayList<>();
        collectAll(root, alive);
        root = null;
        nodes = 0;
        deleted.clear();
        for (String word : alive) {
            add(word);
        }
    }

    private void collectAll(Node node, List<String> alive) {
        if (node == null) {
            return;
        }
        if (!deleted.contains(node.word)) {
            alive.add(node.word);
        }
        for (Node child : node.children.values()) {
            collectAll(child, alive);
        }
    }

    public List<String> search(String query, int radius) {
        List<String> matches = new ArrayList<>();
        search(root, query, radius, matches);
        return matches;
    }

    private void search(Node node, String query, int radius, List<String> matches) {
        if (node == null) {
            return;
        }
        int distance = Levenshtein.distance(query, node.word);
        if (distance <= radius && !deleted.contains(node.word)) {
            matches.add(node.word);
        }
        for (int key = distance - radius; key <= distance + radius; key++) {
            search(node.children.get(key), query, radius, matches);
        }
    }
}
