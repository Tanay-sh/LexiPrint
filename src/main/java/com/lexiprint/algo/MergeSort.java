package com.lexiprint.algo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Hand-written top-down merge sort. O(n log n) time, O(n) extra space, stable. */
public class MergeSort {

    public static <T> void sort(List<T> list, Comparator<? super T> order) {
        if (list.size() < 2) {
            return;   // 0 or 1 items are already sorted
        }
        int middle = list.size() / 2;
        List<T> left = new ArrayList<>(list.subList(0, middle));
        List<T> right = new ArrayList<>(list.subList(middle, list.size()));
        sort(left, order);
        sort(right, order);

        // Merge: keep taking the smaller front item of the two sorted halves.
        int l = 0;
        int r = 0;
        for (int i = 0; i < list.size(); i++) {
            // "<= 0" takes from the left on a tie, which keeps the sort stable.
            if (r >= right.size() || (l < left.size() && order.compare(left.get(l), right.get(r)) <= 0)) {
                list.set(i, left.get(l++));
            } else {
                list.set(i, right.get(r++));
            }
        }
    }
}
