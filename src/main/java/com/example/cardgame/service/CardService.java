package com.example.cardgame.service;

import com.example.cardgame.core.Card;
import com.example.cardgame.core.Suit;
import com.example.cardgame.db.CardsDao.CardCount;
import com.example.cardgame.db.Database;
import com.example.cardgame.exceptions.ConflictException;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.example.cardgame.service.GameService.getActiveGame;
import static com.example.cardgame.service.GameService.lockForShoeChange;
import static com.example.cardgame.service.GameService.requireInGame;

public class CardService {
    private final Database db;
    private final Shoe shoe;
    private final int maxCardsPerGame;

    public CardService(Database db, Shoe shoe, int maxCardsPerGame) {
        this.db = db;
        this.shoe = shoe;
        this.maxCardsPerGame = maxCardsPerGame;
    }

    public void addDeck(long gameId) {
        db.useTransaction(d -> {
            long version = lockForShoeChange(d, gameId);
            if (d.cards().countInGame(gameId) + Card.DECK_SIZE > maxCardsPerGame) {
                throw new ConflictException("Game " + gameId + " would exceed " + maxCardsPerGame + " cards");
            }
            List<Card> deck = Card.deck().stream().map(Card::parse).toList();
            long[] ids = d.cards().insert(gameId,
                    deck.stream().map(card -> String.valueOf(card.suit().letter())).toList(),
                    deck.stream().map(Card::value).toList());
            shoe.add(d, gameId, Arrays.stream(ids).boxed().toList(), version);
        });
    }

    public void shuffleShoe(long gameId) {
        db.useTransaction(d -> {
            shoe.shuffle(d, gameId, lockForShoeChange(d, gameId));
        });
    }

    public int dealCards(long gameId, long playerId, int count) {
        return db.inTransaction(d -> {
            long version = lockForShoeChange(d, gameId);
            requireInGame(d, gameId, playerId);
            List<Long> taken = shoe.take(d, gameId, count, version);
            // Count what the database actually dealt, as a safeguard in case the order holds a stale id.
            return taken.isEmpty() ? 0 : d.cards().deal(gameId, playerId, taken);
        });
    }

    public List<String> getPlayerCards(long gameId, long playerId) {
        return db.withDaos(d -> {
            getActiveGame(d, gameId);
            requireInGame(d, gameId, playerId);
            return d.cards().hand(gameId, playerId).stream().map(Card::code).toList();
        });
    }

    public Map<Suit, Integer> getUndealtPerSuit(long gameId) {
        Map<Suit, Integer> counts = new EnumMap<>(Suit.class);
        for (Suit suit : Suit.values()) {
            counts.put(suit, 0);
        }
        for (CardCount count : undealtCounts(gameId)) {
            counts.merge(count.suit(), count.count(), Integer::sum);
        }
        return counts;
    }

    public Map<Suit, Map<Integer, Integer>> getUndealtPerSuitAndValue(long gameId) {
        Map<Suit, Map<Integer, Integer>> counts = new EnumMap<>(Suit.class);
        for (Suit suit : Suit.values()) {
            Map<Integer, Integer> perValue = new TreeMap<>();
            for (int value = 1; value <= Card.RANKS_PER_SUIT; value++) {
                perValue.put(value, 0);
            }
            counts.put(suit, perValue);
        }
        for (CardCount count : undealtCounts(gameId)) {
            counts.get(count.suit()).put(count.value(), count.count());
        }
        return counts;
    }

    private List<CardCount> undealtCounts(long gameId) {
        return db.withDaos(d -> {
            getActiveGame(d, gameId);
            return d.cards().undealtCounts(gameId);
        });
    }
}
