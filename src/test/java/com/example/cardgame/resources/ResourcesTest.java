package com.example.cardgame.resources;

import com.example.cardgame.CardGameApplication;
import com.example.cardgame.core.Card;
import com.example.cardgame.core.Suit;
import com.example.cardgame.exceptions.ConflictException;
import com.example.cardgame.exceptions.ResourceNotFoundException;
import com.example.cardgame.service.CardService;
import com.example.cardgame.service.GameService;
import com.example.cardgame.service.PlayerService;
import com.fasterxml.jackson.databind.JsonNode;
import io.dropwizard.jackson.Jackson;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import io.dropwizard.testing.junit5.ResourceExtension;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(DropwizardExtensionsSupport.class)
class ResourcesTest {
    private static final PlayerService PLAYERS = mock(PlayerService.class);
    private static final GameService GAMES = mock(GameService.class);
    private static final CardService CARDS = mock(CardService.class);

    private static final ResourceExtension RESOURCES = buildResources();

    private static ResourceExtension buildResources() {
        ResourceExtension.Builder builder = ResourceExtension.builder()
                .setMapper(CardGameApplication.configureJson(Jackson.newObjectMapper()))
                .setValidator(CardGameApplication.englishValidatorFactory().getValidator())
                .setRegisterDefaultExceptionMappers(false)
                .addResource(new PlayerResource(PLAYERS))
                .addResource(new GameResource(GAMES))
                .addResource(new CardResource(CARDS))
                .addResource(new LeaderboardResource(GAMES));
        ExceptionMappers.all().forEach(builder::addProvider);
        return builder.build();
    }

    @AfterEach
    void resetMocks() {
        reset(PLAYERS, GAMES, CARDS);
    }

    @Test
    void createPlayer() {
        when(PLAYERS.createPlayer("alice")).thenReturn(7L);

        Response response = post(RESOURCES.target("/api/v1/players").queryParam("name", "alice"));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.readEntity(JsonNode.class).get("id").asLong()).isEqualTo(7);
    }

    @Test
    void createPlayerRequiresName() {
        Response missing = post(RESOURCES.target("/api/v1/players"));
        Response blank = post(RESOURCES.target("/api/v1/players").queryParam("name", " "));

        assertThat(missing.getStatus()).isEqualTo(400);
        assertThat(message(missing)).isEqualTo("name must not be blank");
        assertThat(blank.getStatus()).isEqualTo(400);
        assertThat(message(blank)).isEqualTo("name must not be blank");
        verifyNoInteractions(PLAYERS);
    }

    @Test
    void createGameWithOptionalPlayer() {
        when(GAMES.createGame(3L)).thenReturn(10L);
        when(GAMES.createGame(null)).thenReturn(11L);

        Response withPlayer = post(RESOURCES.target("/api/v1/games").queryParam("playerId", 3));
        Response withoutPlayer = post("/api/v1/games");

        assertThat(withPlayer.getStatus()).isEqualTo(200);
        assertThat(withPlayer.readEntity(JsonNode.class).get("id").asLong()).isEqualTo(10);
        assertThat(withoutPlayer.getStatus()).isEqualTo(200);
        assertThat(withoutPlayer.readEntity(JsonNode.class).get("id").asLong()).isEqualTo(11);
    }

    @Test
    void addPlayer() {
        Response response = put("/api/v1/games/1/players/2");

        assertThat(response.getStatus()).isEqualTo(204);
        verify(GAMES).addPlayerToGame(1, 2);
    }

    @Test
    void addPlayerConflictIs409() {
        doThrow(new ConflictException("busy")).when(GAMES).addPlayerToGame(1, 2);

        Response response = put("/api/v1/games/1/players/2");

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(message(response)).isEqualTo("busy");
    }

    @Test
    void missingGameIs404() {
        doThrow(new ResourceNotFoundException("no game")).when(GAMES).endGame(99);

        Response response = post("/api/v1/games/99/end");

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(message(response)).isEqualTo("no game");
    }

    @Test
    void nonPositiveIdsAndCountAre400() {
        assertBadRequest(post("/api/v1/games/0/decks"), "gameId must be greater than 0");
        assertBadRequest(put("/api/v1/games/1/players/-1"), "playerId must be greater than 0");
        assertBadRequest(post(RESOURCES.target("/api/v1/games").queryParam("playerId", 0)),
                "playerId must be greater than 0");
        assertBadRequest(post(RESOURCES.target("/api/v1/games/1/players/2/deal").queryParam("count", 0)),
                "count must be greater than 0");
        assertBadRequest(RESOURCES.target("/api/v1/games/0/leaderboard").request().get(),
                "gameId must be greater than 0");
        verifyNoInteractions(GAMES, CARDS);
    }

    @Test
    void removePlayerReturnsNoContent() {
        Response response = RESOURCES.target("/api/v1/games/1/players/2").request().delete();

        assertThat(response.getStatus()).isEqualTo(204);
        verify(GAMES).removePlayerFromGame(1, 2);
    }

    @Test
    void dealRequiresCount() {
        Response response = post("/api/v1/games/1/players/2/deal");

        assertBadRequest(response, "count must not be null");
        verifyNoInteractions(CARDS);
    }

    @Test
    void nonNumericCountIs400() {
        Response response = post(RESOURCES.target("/api/v1/games/1/players/2/deal").queryParam("count", "abc"));

        assertBadRequest(response, "Invalid value for count");
        verifyNoInteractions(CARDS);
    }

    @Test
    void dealReturnsTheDealtCards() {
        when(CARDS.dealCards(1, 2, 5)).thenReturn(List.of(new Card(Suit.HEARTS, 1), new Card(Suit.SPADES, 10)));

        Response response = post(RESOURCES.target("/api/v1/games/1/players/2/deal").queryParam("count", 5));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.readEntity(JsonNode.class).get("cards"))
                .extracting(JsonNode::toString)
                .containsExactly("{\"suit\":\"hearts\",\"value\":1}", "{\"suit\":\"spades\",\"value\":10}");
    }

    private static void assertBadRequest(Response response, String expectedMessage) {
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(message(response)).isEqualTo(expectedMessage);
    }

    private static String message(Response response) {
        return response.readEntity(JsonNode.class).get("message").asText();
    }

    private static Response post(String path) {
        return post(RESOURCES.target(path));
    }

    private static Response post(WebTarget target) {
        return target.request().post(Entity.text(""));
    }

    private static Response put(String path) {
        return RESOURCES.target(path).request().put(Entity.text(""));
    }
}
