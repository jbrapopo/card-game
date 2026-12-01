package com.example.cardgame.db;

import redis.clients.jedis.UnifiedJedis;

import java.util.List;

/** Stores each game's shoe as a Redis list of card ids, front of the shoe first. */
public class RedisShoeOrder implements ShoeOrder {
    private final UnifiedJedis redis;

    public RedisShoeOrder(UnifiedJedis redis) {
        this.redis = redis;
    }

    @Override
    public boolean exists(long gameId) {
        return redis.exists(key(gameId));
    }

    @Override
    public List<Long> take(long gameId, int count) {
        List<String> ids = redis.lpop(key(gameId), count);
        return ids == null ? List.of() : ids.stream().map(Long::valueOf).toList();
    }

    @Override
    public void replace(long gameId, List<Long> cardIds) {
        redis.del(key(gameId));
        append(gameId, cardIds);
    }

    @Override
    public void append(long gameId, List<Long> cardIds) {
        if (!cardIds.isEmpty()) {
            redis.rpush(key(gameId), cardIds.stream().map(String::valueOf).toArray(String[]::new));
        }
    }

    @Override
    public void delete(long gameId) {
        redis.del(key(gameId));
    }

    private static String key(long gameId) {
        return "game:" + gameId + ":shoe";
    }
}
