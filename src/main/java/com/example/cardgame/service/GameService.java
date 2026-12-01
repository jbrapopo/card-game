package com.example.cardgame.service;

import com.example.cardgame.core.LeaderboardEntry;
import com.example.cardgame.db.Database;
import com.example.cardgame.db.Database.Daos;
import com.example.cardgame.exceptions.ConflictException;
import com.example.cardgame.exceptions.ResourceNotFoundException;

import java.util.List;
import java.util.Optional;

public class GameService {
    private final Database db;
    private final Shoe shoe;

    public GameService(Database db, Shoe shoe) {
        this.db = db;
        this.shoe = shoe;
    }

    public long createGame(Long initialPlayerId) {
        return db.inTransaction(d -> {
            long gameId = d.games().insert();
            if (initialPlayerId != null) {
                assignPlayer(d, gameId, initialPlayerId);
            }
            return gameId;
        });
    }

    public void addPlayerToGame(long gameId, long playerId) {
        db.useTransaction(d -> {
            lockActiveGame(d, gameId);
            if (d.players().isInGame(playerId, gameId)) {
                return;   // already in this game, so there is nothing to do
            }
            assignPlayer(d, gameId, playerId);
        });
    }

    public int removePlayerFromGame(long gameId, long playerId) {
        return db.inTransaction(d -> {
            long version = lockForShoeChange(d, gameId);
            requireInGame(d, gameId, playerId);
            List<Long> hand = d.cards().handIds(gameId, playerId);
            d.cards().returnToShoe(gameId, playerId);
            d.players().unassignGame(playerId, gameId);
            shoe.add(d, gameId, hand, version);
            return hand.size();
        });
    }

    public void endGame(long gameId) {
        db.useTransaction(d -> {
            lockActiveGame(d, gameId);
            for (LeaderboardEntry entry : d.cards().leaderboard(gameId)) {
                d.gamesPlayed().insert(gameId, entry.playerId(), entry.numberOfCards());
            }
            d.cards().deactivate(gameId);
            d.players().unassignAllForGame(gameId);
            d.games().end(gameId);
            shoe.delete(gameId);
        });
    }

    public List<LeaderboardEntry> getLeaderboard(long gameId) {
        return db.withDaos(d -> {
            getActiveGame(d, gameId);
            return d.cards().leaderboard(gameId);
        });
    }

    private static void assignPlayer(Daos d, long gameId, long playerId) {
        requirePlayerExists(d, playerId);
        if (d.players().assignGame(playerId, gameId) == 0) {
            throw new ConflictException("Player " + playerId + " is already in an active game");
        }
    }

    static void requirePlayerExists(Daos d, long playerId) {
        if (!d.players().exists(playerId)) {
            throw new ResourceNotFoundException("Player " + playerId + " not found");
        }
    }

    static void requireInGame(Daos d, long gameId, long playerId) {
        if (!d.players().isInGame(playerId, gameId)) {
            requirePlayerExists(d, playerId);
            throw new ConflictException("Player " + playerId + " is not in game " + gameId);
        }
    }

    /**
     * For changes to the shoe: checks the game is active, locks its row until the transaction ends, and
     * increments its shoe version. Returns the new version.
     */
    static long lockForShoeChange(Daos d, long gameId) {
        Optional<Long> version = d.games().lockAndBumpShoeVersion(gameId);
        if (version.isEmpty()) {
            getActiveGame(d, gameId);   // throws "not found" or "not active"
            throw new IllegalStateException("Game " + gameId + " could not be locked");
        }
        return version.get();
    }

    /** Checks the game is active and locks its row until the transaction ends. Use before changing a game. */
    static void lockActiveGame(Daos d, long gameId) {
        requireActive(d.games().lockAndCheckActive(gameId), gameId);
    }

    /** Checks the game is active, without locking. Use for read-only requests. */
    static void getActiveGame(Daos d, long gameId) {
        requireActive(d.games().checkActive(gameId), gameId);
    }

    private static void requireActive(Optional<Boolean> active, long gameId) {
        if (active.isEmpty()) {
            throw new ResourceNotFoundException("Game " + gameId + " not found");
        }
        if (!active.get()) {
            throw new ConflictException("Game " + gameId + " is not active");
        }
    }
}
