package com.example.cardgame.db;

import java.util.List;

/**
 * The order of the card ids in a game's shoe. The cards table is the source of truth for which cards are
 * undealt; this only remembers their order, and may lose it (for example if Redis restarts).
 */
public interface ShoeOrder {

    /** Whether an order is stored for the game. An empty shoe has no stored order. */
    boolean exists(long gameId);

    /** Removes and returns up to count card ids from the front of the shoe. */
    List<Long> take(long gameId, int count);

    /** Replaces the whole order, e.g. after a shuffle. */
    void replace(long gameId, List<Long> cardIds);

    /** Adds card ids to the end of the shoe. */
    void append(long gameId, List<Long> cardIds);

    void delete(long gameId);
}
