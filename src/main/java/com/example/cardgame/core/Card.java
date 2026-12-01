package com.example.cardgame.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A card and its code: rank (A, 2..10, J, Q, K) followed by suit letter, e.g. AH, 10S, KD. */
public record Card(Suit suit, int value) {
    public static final int RANKS_PER_SUIT = 13;
    public static final int DECK_SIZE = 52;

    private static final List<String> RANKS =
            List.of("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K");

    public Card {
        Objects.requireNonNull(suit, "Card suit must not be null");
        if (value < 1 || value > RANKS_PER_SUIT) {
            throw new IllegalArgumentException(
                    "Card value must be between 1 (Ace) and 13 (King), but was " + value);
        }
    }

    public String code() {
        return RANKS.get(value - 1) + suit.letter();
    }

    public static Card parse(String code) {
        int value = RANKS.indexOf(code.substring(0, code.length() - 1)) + 1;
        if (value == 0) {
            throw new IllegalArgumentException("Unknown card: " + code);
        }
        return new Card(Suit.fromLetter(code.charAt(code.length() - 1)), value);
    }

    public static List<String> deck() {
        List<String> deck = new ArrayList<>(DECK_SIZE);
        for (Suit suit : Suit.values()) {
            for (int value = 1; value <= RANKS_PER_SUIT; value++) {
                deck.add(new Card(suit, value).code());
            }
        }
        return deck;
    }
}
