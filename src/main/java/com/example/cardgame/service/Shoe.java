package com.example.cardgame.service;

import com.example.cardgame.core.Shuffler;
import com.example.cardgame.db.Database.Daos;
import com.example.cardgame.db.ShoeOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A game's shoe: which cards are undealt comes from the cards table, and their order from {@link ShoeOrder}.
 * If the order is ever lost, shuffling rebuilds it from the cards table. Callers must hold the game's row lock.
 */
public class Shoe {
    private final ShoeOrder order;
    private final RandomGenerator random;

    public Shoe(ShoeOrder order, RandomGenerator random) {
        this.order = order;
        this.random = random;
    }

    /** Shuffles all undealt cards of the game. */
    void shuffle(Daos d, long gameId) {
        List<Long> undealt = new ArrayList<>(d.cards().undealtIds(gameId));
        Shuffler.shuffle(undealt, random);
        order.replace(gameId, undealt);
    }

    /** Removes and returns up to count card ids from the front of the shoe. */
    List<Long> take(long gameId, int count) {
        return order.take(gameId, count);
    }

    /** Adds cards that were just put in the shoe (a new deck, or a removed player's hand) to its end. */
    void add(long gameId, List<Long> cardIds) {
        order.append(gameId, cardIds);
    }

    void delete(long gameId) {
        order.delete(gameId);
    }
}
