package com.example.cardgame.db;

import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;

import java.util.function.Consumer;
import java.util.function.Function;

/** Gives services DAOs that share one database connection, with or without a transaction. */
public class Database {
    public record Daos(PlayersDao players, GamesDao games, GamesPlayedDao gamesPlayed, CardsDao cards) {
    }

    private final Jdbi jdbi;

    public Database(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    /** Runs work in one transaction: all of its writes commit together or roll back together. */
    public <T> T inTransaction(Function<Daos, T> work) {
        return jdbi.inTransaction(handle -> work.apply(daos(handle)));
    }

    public void useTransaction(Consumer<Daos> work) {
        inTransaction(daos -> {
            work.accept(daos);
            return null;
        });
    }

    /** Runs work without a transaction: each statement commits on its own. For reads and single writes. */
    public <T> T withDaos(Function<Daos, T> work) {
        return jdbi.withHandle(handle -> work.apply(daos(handle)));
    }

    private static Daos daos(Handle handle) {
        return new Daos(
                handle.attach(PlayersDao.class),
                handle.attach(GamesDao.class),
                handle.attach(GamesPlayedDao.class),
                handle.attach(CardsDao.class));
    }
}
