package com.example.cardgame.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CardTest {

    @Test
    void acceptsAceThroughKing() {
        assertThat(new Card(Suit.HEARTS, 1).code()).isEqualTo("AH");
        assertThat(new Card(Suit.SPADES, 13).code()).isEqualTo("KS");
    }

    @Test
    void rejectsNullSuit() {
        assertThatThrownBy(() -> new Card(null, 5))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Card suit must not be null");
    }

    @Test
    void rejectsValueBelowAce() {
        assertThatThrownBy(() -> new Card(Suit.HEARTS, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Card value must be between 1 (Ace) and 13 (King), but was 0");
    }

    @Test
    void rejectsValueAboveKing() {
        assertThatThrownBy(() -> new Card(Suit.CLUBS, 14))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Card value must be between 1 (Ace) and 13 (King), but was 14");
    }

    @Test
    void deckHasEveryCardExactlyOnce() {
        List<String> deck = Card.deck();

        assertThat(deck).hasSize(Card.DECK_SIZE).doesNotHaveDuplicates();
        assertThat(deck).startsWith("AH", "2H").contains("10D", "QC").endsWith("KS");
    }

    @Test
    void parseIsTheReverseOfCode() {
        for (String code : Card.deck()) {
            assertThat(Card.parse(code).code()).isEqualTo(code);
        }
        assertThat(Card.parse("10S")).isEqualTo(new Card(Suit.SPADES, 10));
    }

    @Test
    void parseRejectsUnknownRank() {
        assertThatThrownBy(() -> Card.parse("1H"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown card: 1H");
    }

    @Test
    void parseRejectsUnknownSuit() {
        assertThatThrownBy(() -> Card.parse("AX"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown suit: X");
    }
}
