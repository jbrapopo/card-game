package com.example.cardgame.db;

import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.GetGeneratedKeys;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;

import java.util.Optional;

public interface GamesDao {
    String IS_ACTIVE = "SELECT ended_at IS NULL FROM games WHERE id = :id";

    @SqlUpdate("INSERT INTO games DEFAULT VALUES")
    @GetGeneratedKeys("id")
    long insert();

    /** Whether the game is active: empty if there is no such game, false if it has ended. */
    @SqlQuery(IS_ACTIVE)
    Optional<Boolean> checkActive(@Bind("id") long id);

    /** Like checkActive, but also locks the game's row until the transaction ends. */
    @SqlQuery(IS_ACTIVE + " FOR UPDATE")
    Optional<Boolean> lockAndCheckActive(@Bind("id") long id);

    @SqlUpdate("UPDATE games SET ended_at = now(), updated_at = now() WHERE id = :id")
    void end(@Bind("id") long id);
}
