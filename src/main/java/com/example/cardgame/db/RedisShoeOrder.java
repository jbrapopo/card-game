package com.example.cardgame.db;

import redis.clients.jedis.UnifiedJedis;

import java.util.List;

/**
 * The order of the card ids in a game's shoe, stored as a Redis list (front of the shoe first), plus the shoe
 * version (from the games table) that the order matches. The cards table is the source of truth for which
 * cards are undealt; this only remembers their order.
 */
public class RedisShoeOrder {
    private final UnifiedJedis redis;

    public RedisShoeOrder(UnifiedJedis redis) {
        this.redis = redis;
    }

    /** The shoe version this order matches, or null if none is stored (e.g. Redis lost its data). */
    public Long version(long gameId) {
        String version = redis.get(versionKey(gameId));
        return version == null ? null : Long.valueOf(version);
    }

    public void setVersion(long gameId, long version) {
        redis.set(versionKey(gameId), String.valueOf(version));
    }

    /** Removes and returns up to count card ids from the front of the shoe. */
    public List<Long> take(long gameId, int count) {
        List<String> ids = redis.lpop(orderKey(gameId), count);
        return ids == null ? List.of() : ids.stream().map(Long::valueOf).toList();
    }

    /** Replaces the whole order, e.g. after a shuffle. */
    public void replace(long gameId, List<Long> cardIds) {
        redis.del(orderKey(gameId));
        append(gameId, cardIds);
    }

    /** Adds card ids to the end of the shoe. */
    public void append(long gameId, List<Long> cardIds) {
        if (!cardIds.isEmpty()) {
            redis.rpush(orderKey(gameId), cardIds.stream().map(String::valueOf).toArray(String[]::new));
        }
    }

    /** Removes the order and its version. */
    public void delete(long gameId) {
        redis.del(orderKey(gameId), versionKey(gameId));
    }

    private static String orderKey(long gameId) {
        return "game:" + gameId + ":shoe";
    }

    private static String versionKey(long gameId) {
        return "game:" + gameId + ":shoe-version";
    }
}
