package com.example.cardgame;

import com.example.cardgame.core.Card;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.dropwizard.core.Configuration;
import io.dropwizard.db.DataSourceFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class CardGameConfiguration extends Configuration {
    @Valid
    @NotNull
    @JsonProperty("database")
    private DataSourceFactory database = new DataSourceFactory();

    @Valid
    @NotNull
    @JsonProperty("redis")
    private RedisConfiguration redis = new RedisConfiguration();

    @Min(Card.DECK_SIZE)
    @JsonProperty("max_cards_per_game")
    private int maxCardsPerGame = 8 * Card.DECK_SIZE;

    public DataSourceFactory getDatabase() {
        return database;
    }

    public RedisConfiguration getRedis() {
        return redis;
    }

    public int getMaxCardsPerGame() {
        return maxCardsPerGame;
    }

    public static class RedisConfiguration {
        @NotEmpty
        @JsonProperty("host")
        private String host = "localhost";

        @Min(1)
        @Max(65535)
        @JsonProperty("port")
        private int port = 6379;

        public String getHost() {
            return host;
        }

        public int getPort() {
            return port;
        }
    }
}
