package com.example.cardgame.service;

import com.example.cardgame.core.LeaderboardEntry;
import com.example.cardgame.exceptions.ConflictException;
import com.example.cardgame.exceptions.ResourceNotFoundException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Each failure test sets up a valid scenario, breaks exactly one thing, and checks the exact error message
 * and that nothing was changed.
 */
class GameServiceTest {
    private final Fakes fakes = new Fakes();
    private final GameService service = new GameService(fakes.db, fakes.shoe);

    @Test
    void createGameWithoutPlayer() {
        when(fakes.games.insert()).thenReturn(10L);

        assertThat(service.createGame(null)).isEqualTo(10L);
        verify(fakes.players, never()).assignGame(anyLong(), anyLong());
    }

    @Test
    void createGameWithInitialPlayer() {
        when(fakes.games.insert()).thenReturn(10L);
        fakes.playerExists(5);
        when(fakes.players.assignGame(5, 10)).thenReturn(1);

        assertThat(service.createGame(5L)).isEqualTo(10L);
        verify(fakes.players).assignGame(5, 10);
    }

    @Test
    void createGameConflictsWhenPlayerAlreadyInActiveGame() {
        when(fakes.games.insert()).thenReturn(10L);
        fakes.playerExists(5);
        when(fakes.players.assignGame(5, 10)).thenReturn(0);

        assertError(() -> service.createGame(5L), ConflictException.class, "Player 5 is already in an active game");
    }

    @Test
    void createGameNotFoundForMissingPlayer() {
        when(fakes.games.insert()).thenReturn(10L);

        assertError(() -> service.createGame(5L), ResourceNotFoundException.class, "Player 5 not found");
        verify(fakes.players, never()).assignGame(anyLong(), anyLong());
    }

    @Test
    void addPlayerToGame() {
        fakes.activeGame(1);
        fakes.playerExists(2);
        when(fakes.players.assignGame(2, 1)).thenReturn(1);

        service.addPlayerToGame(1, 2);

        verify(fakes.players).assignGame(2, 1);
    }

    @Test
    void addPlayerAlreadyInThisGameChangesNothing() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);

        service.addPlayerToGame(1, 2);

        verify(fakes.players, never()).assignGame(anyLong(), anyLong());
    }

    @Test
    void addPlayerConflictsWhenPlayerAlreadyInAnotherGame() {
        fakes.activeGame(1);
        fakes.playerExists(2);
        when(fakes.players.assignGame(2, 1)).thenReturn(0);

        assertError(() -> service.addPlayerToGame(1, 2), ConflictException.class,
                "Player 2 is already in an active game");
    }

    @Test
    void addPlayerConflictsWhenGameEnded() {
        fakes.endedGame(1);

        assertError(() -> service.addPlayerToGame(1, 2), ConflictException.class, "Game 1 is not active");
        verify(fakes.players, never()).assignGame(anyLong(), anyLong());
    }

    @Test
    void addPlayerNotFoundForMissingGame() {
        assertError(() -> service.addPlayerToGame(1, 2), ResourceNotFoundException.class, "Game 1 not found");
        verify(fakes.players, never()).assignGame(anyLong(), anyLong());
    }

    @Test
    void removePlayerReturnsCardsToEndOfShoe() {
        fakes.activeGame(1);
        fakes.playerInGame(2, 1);
        when(fakes.cards.handIds(1, 2)).thenReturn(List.of(7L, 8L));

        assertThat(service.removePlayerFromGame(1, 2)).isEqualTo(2);

        verify(fakes.cards).returnToShoe(1, 2);
        verify(fakes.players).unassignGame(2, 1);
        verify(fakes.shoeOrder).append(1, List.of(7L, 8L));
    }

    @Test
    void removePlayerConflictsWhenNotInGame() {
        fakes.activeGame(1);
        fakes.playerExists(2);

        assertError(() -> service.removePlayerFromGame(1, 2), ConflictException.class, "Player 2 is not in game 1");
        verify(fakes.cards, never()).returnToShoe(anyLong(), anyLong());
        verify(fakes.players, never()).unassignGame(anyLong(), anyLong());
        verify(fakes.shoeOrder, never()).append(anyLong(), anyList());
    }

    @Test
    void removePlayerNotFoundForMissingPlayer() {
        fakes.activeGame(1);

        assertError(() -> service.removePlayerFromGame(1, 2), ResourceNotFoundException.class, "Player 2 not found");
        verify(fakes.cards, never()).returnToShoe(anyLong(), anyLong());
    }

    @Test
    void removePlayerNotFoundForMissingGame() {
        assertError(() -> service.removePlayerFromGame(1, 2), ResourceNotFoundException.class, "Game 1 not found");
        verify(fakes.cards, never()).returnToShoe(anyLong(), anyLong());
    }

    @Test
    void endGameRecordsCardCountsDeactivatesCardsAndFreesPlayers() {
        fakes.activeGame(1);
        when(fakes.cards.leaderboard(1)).thenReturn(List.of(
                new LeaderboardEntry(2, 2, 14), new LeaderboardEntry(3, 0, 0)));

        service.endGame(1);

        verify(fakes.gamesPlayed).insert(1, 2, 2);
        verify(fakes.gamesPlayed).insert(1, 3, 0);
        verify(fakes.cards).deactivate(1);
        verify(fakes.players).unassignAllForGame(1);
        verify(fakes.games).end(1);
        verify(fakes.shoeOrder).delete(1);
    }

    @Test
    void endGameConflictsWhenAlreadyEnded() {
        fakes.endedGame(1);

        assertError(() -> service.endGame(1), ConflictException.class, "Game 1 is not active");
        verify(fakes.gamesPlayed, never()).insert(anyLong(), anyLong(), anyInt());
        verify(fakes.cards, never()).deactivate(anyLong());
        verify(fakes.games, never()).end(anyLong());
        verify(fakes.shoeOrder, never()).delete(anyLong());
    }

    @Test
    void leaderboardComesFromTheCardsTable() {
        fakes.activeGame(1);
        List<LeaderboardEntry> entries = List.of(new LeaderboardEntry(4, 2, 21), new LeaderboardEntry(2, 2, 3));
        when(fakes.cards.leaderboard(1)).thenReturn(entries);

        assertThat(service.getLeaderboard(1)).isEqualTo(entries);
    }

    @Test
    void leaderboardConflictsWhenGameEnded() {
        fakes.endedGame(1);

        assertError(() -> service.getLeaderboard(1), ConflictException.class, "Game 1 is not active");
    }

    static void assertError(ThrowingCallable call, Class<? extends RuntimeException> type, String message) {
        assertThatThrownBy(call).isExactlyInstanceOf(type).hasMessage(message);
    }
}
