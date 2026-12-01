package com.example.cardgame.core;

import java.util.Locale;

public enum Suit {
    HEARTS('H'), DIAMONDS('D'), CLUBS('C'), SPADES('S');

    private final char letter;

    Suit(char letter) {
        this.letter = letter;
    }

    public char letter() {
        return letter;
    }

    public static Suit fromLetter(char letter) {
        for (Suit suit : values()) {
            if (suit.letter == letter) {
                return suit;
            }
        }
        throw new IllegalArgumentException("Unknown suit: " + letter);
    }

    @Override
    public String toString() {
        return name().toLowerCase(Locale.ROOT);
    }
}
