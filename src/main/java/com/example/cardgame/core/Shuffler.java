package com.example.cardgame.core;

import java.util.List;
import java.util.random.RandomGenerator;

public final class Shuffler {
    private Shuffler() {
    }

    /** Fisher-Yates shuffle in place. */
    public static <T> void shuffle(List<T> items, RandomGenerator random) {
        for (int i = items.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            T swap = items.get(i);
            items.set(i, items.get(j));
            items.set(j, swap);
        }
    }
}
