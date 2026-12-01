package com.example.cardgame.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class PlayerServiceTest {
    private final Fakes fakes = new Fakes();
    private final PlayerService service = new PlayerService(fakes.db);

    @Test
    void createPlayerReturnsId() {
        when(fakes.players.insert("alice")).thenReturn(7L);

        assertThat(service.createPlayer("alice")).isEqualTo(7L);
    }

    @Test
    void createPlayerTrimsName() {
        when(fakes.players.insert("alice")).thenReturn(7L);

        assertThat(service.createPlayer("  alice ")).isEqualTo(7L);
    }
}
