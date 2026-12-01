package com.example.cardgame.db;

import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;

public interface GamesPlayedDao {
    @SqlUpdate("INSERT INTO games_played (game_id, player_id, number_of_cards) VALUES (:gameId, :playerId, :numberOfCards)")
    void insert(@Bind("gameId") long gameId, @Bind("playerId") long playerId, @Bind("numberOfCards") int numberOfCards);
}
