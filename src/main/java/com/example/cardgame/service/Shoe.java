package com.example.cardgame.service;

import com.example.cardgame.core.Shuffler;
import com.example.cardgame.db.Database.Daos;
import com.example.cardgame.db.RedisShoeOrder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * A game's shoe: which cards are undealt comes from the cards table, and their order from {@link RedisShoeOrder}.
 *
 * <p>Redis changes are not rolled back with the database, so the games table keeps a shoe version that every
 * shoe change increments. Each change passes in its new version: if Redis does not hold the previous one, a
 * change made by a failed transaction (or lost data) has left the order out of date, and it is rebuilt by
 * reshuffling the undealt cards. Redis records the new version before the order is changed, so a later
 * failure always leaves the versions different. Callers must hold the game's row lock.
 */
public class Shoe {
    private final RedisShoeOrder order;
    private final RandomGenerator random;

    public Shoe(RedisShoeOrder order, RandomGenerator random) {
        this.order = order;
        this.random = random;
    }

    /** Shuffles all undealt cards of the game. */
    void shuffle(Daos d, long gameId, long version) {
        order.setVersion(gameId, version);
        reshuffle(gameId, d.cards().undealtIds(gameId));
    }

    /** Removes and returns up to count card ids from the front of the shoe. */
    List<Long> take(Daos d, long gameId, int count, long version) {
        rebuildIfOutOfDate(d, gameId, version, List.of());
        order.setVersion(gameId, version);
        return order.take(gameId, count);
    }

    /** Adds cards that were just put in the shoe (a new deck, or a removed player's hand) to its end. */
    void add(Daos d, long gameId, List<Long> cardIds, long version) {
        rebuildIfOutOfDate(d, gameId, version, cardIds);
        order.setVersion(gameId, version);
        order.append(gameId, cardIds);
    }

    void delete(long gameId) {
        order.delete(gameId);
    }

    /** Rebuilds the order if Redis missed a change; cards being added are left out so they still go last. */
    private void rebuildIfOutOfDate(Daos d, long gameId, long version, Collection<Long> beingAdded) {
        if (Objects.equals(order.version(gameId), version - 1)) {
            return;
        }
        List<Long> undealt = new ArrayList<>(d.cards().undealtIds(gameId));
        undealt.removeAll(beingAdded);
        reshuffle(gameId, undealt);
    }

    private void reshuffle(long gameId, List<Long> undealt) {
        List<Long> shuffled = new ArrayList<>(undealt);
        Shuffler.shuffle(shuffled, random);
        order.replace(gameId, shuffled);
    }
}
