package com.example.cardgame.service;

import com.example.cardgame.db.CardsDao;
import com.example.cardgame.db.Database;
import com.example.cardgame.db.Database.Daos;
import com.example.cardgame.db.GamesDao;
import com.example.cardgame.db.GamesPlayedDao;
import com.example.cardgame.db.PlayersDao;
import com.example.cardgame.db.ShoeOrder;

import java.util.Optional;
import java.util.Random;
import java.util.function.Function;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Mocked DAOs and shoe order, and a Database that runs work directly against them. */
class Fakes {
    final PlayersDao players = mock(PlayersDao.class);
    final GamesDao games = mock(GamesDao.class);
    final GamesPlayedDao gamesPlayed = mock(GamesPlayedDao.class);
    final CardsDao cards = mock(CardsDao.class);
    final ShoeOrder shoeOrder = mock(ShoeOrder.class);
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

    void activeGame(long id) {
        stubGame(id, true);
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
