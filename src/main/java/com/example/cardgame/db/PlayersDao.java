package com.example.cardgame.db;

import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.GetGeneratedKeys;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;

public interface PlayersDao {
    @SqlUpdate("INSERT INTO players (name) VALUES (:name)")
    @GetGeneratedKeys("id")
    long insert(@Bind("name") String name);

    @SqlQuery("SELECT EXISTS (SELECT 1 FROM players WHERE id = :id)")
    boolean exists(@Bind("id") long id);

    @SqlQuery("SELECT EXISTS (SELECT 1 FROM players WHERE id = :id AND game_id = :gameId)")
    boolean isInGame(@Bind("id") long playerId, @Bind("gameId") long gameId);

    @SqlUpdate("UPDATE players SET game_id = :gameId, updated_at = now() WHERE id = :id AND game_id IS NULL")
    int assignGame(@Bind("id") long playerId, @Bind("gameId") long gameId);

    @SqlUpdate("UPDATE players SET game_id = NULL, updated_at = now() WHERE id = :id AND game_id = :gameId")
    int unassignGame(@Bind("id") long playerId, @Bind("gameId") long gameId);

    @SqlUpdate("UPDATE players SET game_id = NULL, updated_at = now() WHERE game_id = :gameId")
    int unassignAllForGame(@Bind("gameId") long gameId);
}
