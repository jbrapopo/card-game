package com.example.cardgame.service;

import com.example.cardgame.core.Card;
import com.example.cardgame.core.Suit;
import com.example.cardgame.db.CardsDao.CardCount;
import com.example.cardgame.exceptions.ConflictException;
import com.example.cardgame.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static com.example.cardgame.service.GameServiceTest.assertError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Each failure test sets up a valid scenario, breaks exactly one thing, and checks the exact error message
 * and that nothing was changed.
 */
class CardServiceTest {
    private static final int MAX_CARDS = 8 * Card.DECK_SIZE;
    private static final Card ACE_OF_HEARTS = new Card(Suit.HEARTS, 1);
    private static final Card KING_OF_SPADES = new Card(Suit.SPADES, 13);

    private final Fakes fakes = new Fakes();
    private final CardService service = new CardService(fakes.db, fakes.shoe, MAX_CARDS);

    @Test
    void addDeckInsertsOneFullDeckAndAppendsItToTheShoe() {
        fakes.activeGame(1);
        long[] newIds = LongStream.rangeClosed(101, 100 + Card.DECK_SIZE).toArray();
        when(fakes.cards.insert(eq(1L), anyList(), anyList())).thenReturn(newIds);

        service.addDeck(1);

        List<Card> deck = Card.deck().stream().map(Card::parse).toList();
        verify(fakes.cards).insert(1,
                deck.stream().map(card -> String.valueOf(card.suit().letter())).toList(),
                deck.stream().map(Card::value).toList());
        verify(fakes.shoeOrder).append(1, LongStream.of(newIds).boxed().toList());
    }

    @Test
    void addDeckAllowedWhenItExactlyReachesTheLimit() {
        fakes.activeGame(1);
        when(fakes.cards.countInGame(1)).thenReturn(MAX_CARDS - Card.DECK_SIZE);
        when(fakes.cards.insert(eq(1L), anyList(), anyList())).thenReturn(new long[Card.DECK_SIZE]);

        service.addDeck(1);

        verify(fakes.cards).insert(eq(1L), anyList(), anyList());
    }

    @Test
    void addDeckConflictsWhenItWouldExceedTheLimitByOne() {
        fakes.activeGame(1);
        when(fakes.cards.countInGame(1)).thenReturn(MAX_CARDS - Card.DECK_SIZE + 1);

        assertError(() -> service.addDeck(1), ConflictException.class, "Game 1 would exceed " + MAX_CARDS + " cards");
        verify(fakes.cards, never()).insert(anyLong(), anyList(), anyList());
        verify(fakes.shoeOrder, never()).append(anyLong(), anyList());
    }

    @Test
    void shuffleReplacesTheShoeOrder() {
        fakes.activeGame(1);
        when(fakes.cards.undealtIds(1)).thenReturn(List.of(1L, 2L, 3L));

        service.shuffleShoe(1);

        verify(fakes.shoeOrder).replace(eq(1L), anyList());
    }

    @Test
    void shuffleConflictsWhenGameEnded() {
        fakes.endedGame(1);

        assertError(() -> service.shuffleShoe(1), ConflictException.class, "Game 1 is not active");
        verify(fakes.shoeOrder, never()).replace(anyLong(), anyList());
    }

    @Test
    void dealTakesCardsFromTheFrontOfTheShoe() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);
        when(fakes.shoeOrder.take(1, 2)).thenReturn(List.of(5L, 6L));
        when(fakes.cards.deal(1, 2, List.of(5L, 6L))).thenReturn(List.of(ACE_OF_HEARTS, KING_OF_SPADES));

        assertThat(service.dealCards(1, 2, 2)).containsExactly(ACE_OF_HEARTS, KING_OF_SPADES);
    }

    @Test
    void dealReportsOnlyCardsTheDatabaseActuallyDealt() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);
        when(fakes.shoeOrder.take(1, 2)).thenReturn(List.of(5L, 99L));   // 99 is a stale id
        when(fakes.cards.deal(1, 2, List.of(5L, 99L))).thenReturn(List.of(ACE_OF_HEARTS));

        assertThat(service.dealCards(1, 2, 2)).containsExactly(ACE_OF_HEARTS);
    }

    @Test
    void partialDealWhenShoeRunsOut() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);
        when(fakes.shoeOrder.take(1, 5)).thenReturn(List.of(5L, 6L)).thenReturn(List.of());
        when(fakes.cards.deal(1, 2, List.of(5L, 6L))).thenReturn(List.of(ACE_OF_HEARTS, KING_OF_SPADES));

        assertThat(service.dealCards(1, 2, 5)).containsExactly(ACE_OF_HEARTS, KING_OF_SPADES);
        assertThat(service.dealCards(1, 2, 5)).isEmpty();

        verify(fakes.cards, times(1)).deal(1, 2, List.of(5L, 6L));
    }

    @Test
    void dealFromAnEmptyOrLostShoeDealsNothing() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);

        assertThat(service.dealCards(1, 2, 2)).isEmpty();
        verify(fakes.cards, never()).deal(anyLong(), anyLong(), anyList());
    }

    @Test
    void dealNotFoundForMissingPlayer() {
        fakes.activeGame(1);

        assertError(() -> service.dealCards(1, 2, 1), ResourceNotFoundException.class, "Player 2 not found");
        verify(fakes.shoeOrder, never()).take(anyLong(), anyInt());
    }

    @Test
    void dealConflictsWhenPlayerNotInGame() {
        fakes.activeGame(1);
        fakes.playerExists(2);

        assertError(() -> service.dealCards(1, 2, 1), ConflictException.class, "Player 2 is not in game 1");
        verify(fakes.shoeOrder, never()).take(anyLong(), anyInt());
    }

    @Test
    void dealConflictsWhenGameEnded() {
        fakes.endedGame(1);

        assertError(() -> service.dealCards(1, 2, 1), ConflictException.class, "Game 1 is not active");
        verify(fakes.cards, never()).deal(anyLong(), anyLong(), anyList());
    }

    @Test
    void dealNotFoundForMissingGame() {
        assertError(() -> service.dealCards(1, 2, 1), ResourceNotFoundException.class, "Game 1 not found");
        verify(fakes.cards, never()).deal(anyLong(), anyLong(), anyList());
    }

    @Test
    void getPlayerCards() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);
        when(fakes.cards.hand(1, 2)).thenReturn(List.of(new Card(Suit.HEARTS, 1), new Card(Suit.SPADES, 10)));

        assertThat(service.getPlayerCards(1, 2)).containsExactly(new Card(Suit.HEARTS, 1), new Card(Suit.SPADES, 10));
    }

    @Test
    void getPlayerCardsConflictsWhenPlayerNotInGame() {
        fakes.activeGame(1);
        fakes.playerExists(2);

        assertError(() -> service.getPlayerCards(1, 2), ConflictException.class, "Player 2 is not in game 1");
    }

    @Test
    void undealtSummaries() {
        fakes.activeGame(1);
        when(fakes.cards.undealtCounts(1)).thenReturn(List.of(
                new CardCount(Suit.HEARTS, 1, 2), new CardCount(Suit.HEARTS, 2, 1), new CardCount(Suit.SPADES, 13, 1)));

        assertThat(service.getUndealtPerSuit(1)).containsExactly(
                Map.entry(Suit.HEARTS, 3), Map.entry(Suit.DIAMONDS, 0),
                Map.entry(Suit.CLUBS, 0), Map.entry(Suit.SPADES, 1));

        Map<Suit, Map<Integer, Integer>> perValue = service.getUndealtPerSuitAndValue(1);
        assertThat(perValue.get(Suit.HEARTS)).hasSize(Card.RANKS_PER_SUIT)
                .containsEntry(1, 2).containsEntry(2, 1).containsEntry(3, 0);
        assertThat(perValue.get(Suit.SPADES)).containsEntry(13, 1);
        assertThat(perValue.get(Suit.DIAMONDS).values()).containsOnly(0);
    }
}
