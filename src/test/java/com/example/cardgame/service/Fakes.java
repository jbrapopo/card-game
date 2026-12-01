package com.example.cardgame.service;

import com.example.cardgame.db.CardsDao;
import com.example.cardgame.db.Database;
import com.example.cardgame.db.Database.Daos;
import com.example.cardgame.db.GamesDao;
import com.example.cardgame.db.GamesPlayedDao;
import com.example.cardgame.db.PlayersDao;
import com.example.cardgame.db.RedisShoeOrder;

import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Mocked DAOs and shoe order, and a Database that runs work directly against them. */
class Fakes {
    final PlayersDao players = mock(PlayersDao.class);
    final GamesDao games = mock(GamesDao.class);
    final GamesPlayedDao gamesPlayed = mock(GamesPlayedDao.class);
    final CardsDao cards = mock(CardsDao.class);
    final RedisShoeOrder shoeOrder = mock(RedisShoeOrder.class);
    final Shoe shoe = new Shoe(shoeOrder, new Random(42));
    final Database db = new Database(null) {
        @Override
        public <T> T inTransaction(Function<Daos, T> work) {
            return work.apply(daos());
        }

        @Override
        public <T> T withDaos(Function<Daos, T> work) {
            return work.apply(daos());
        }
    };

    Daos daos() {
        return new Daos(players, games, gamesPlayed, cards);
    }

    /**
     * An active game whose shoe version increases with each shoe change. The mocked Redis version keeps up
     * with it, as if no transaction ever failed; tests stub shoeOrder.version themselves to simulate a failure.
     */
    void activeGame(long id) {
        stubGame(id, true);
        AtomicLong version = new AtomicLong();
        when(games.lockAndBumpShoeVersion(id)).thenAnswer(call -> Optional.of(version.incrementAndGet()));
        when(shoeOrder.version(id)).thenAnswer(call -> version.get() - 1);
    }

    void endedGame(long id) {
        stubGame(id, false);
    }

    void playerExists(long playerId) {
        when(players.exists(playerId)).thenReturn(true);
    }

    void playerInGame(long playerId, long gameId) {
        playerExists(playerId);
        when(players.isInGame(playerId, gameId)).thenReturn(true);
    }

    private void stubGame(long id, boolean active) {
        when(games.checkActive(id)).thenReturn(Optional.of(active));
        when(games.lockAndCheckActive(id)).thenReturn(Optional.of(active));
    }
}
