package com.example.cardgame.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class ShufflerTest {

    @Test
    void eachPickIsFromTheCardsNotYetChosen() {
        // Records the range of every random pick. 52 cards need 51 picks, from 52 remaining cards down to 2.
        List<Integer> pickRanges = new ArrayList<>();
        RandomGenerator recording = new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int nextInt(int bound) {
                pickRanges.add(bound);
                return 0;
            }
        };

        Shuffler.shuffle(Card.deck(), recording);

        List<Integer> expected = new ArrayList<>();
        for (int remaining = Card.DECK_SIZE; remaining >= 2; remaining--) {
            expected.add(remaining);
        }
        assertThat(pickRanges).isEqualTo(expected);
    }

    @Test
    void everyShuffleContainsEachCardExactlyOnce() {
        for (int seed = 0; seed < 1000; seed++) {
            List<String> deck = Card.deck();

            Shuffler.shuffle(deck, new Random(seed));

            assertThat(deck).hasSize(Card.DECK_SIZE).containsExactlyInAnyOrderElementsOf(Card.deck());
        }
    }

    @Test
    void differentRandomSequencesGiveDifferentOrders() {
        List<String> first = Card.deck();
        List<String> second = Card.deck();

        Shuffler.shuffle(first, new Random(1));
        Shuffler.shuffle(second, new Random(2));

        assertThat(first).isNotEqualTo(second).isNotEqualTo(Card.deck());
    }
}
