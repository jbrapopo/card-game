package com.example.cardgame;

import com.example.cardgame.core.Card;
import com.fasterxml.jackson.databind.JsonNode;
import io.dropwizard.testing.ConfigOverride;
import io.dropwizard.testing.junit5.DropwizardAppExtension;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import redis.clients.jedis.JedisPooled;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests against real PostgreSQL and Redis. Requires Docker. Run with `mvn verify`.
 * Tests share one database, so each test creates its own players and games instead of assuming IDs.
 */
@ExtendWith(DropwizardExtensionsSupport.class)
class CardGameIT {
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        POSTGRES.start();
        REDIS.start();
    }

    private static final DropwizardAppExtension<CardGameConfiguration> APP = new DropwizardAppExtension<>(
            CardGameApplication.class, "config.yml",
            ConfigOverride.randomPorts(),
            ConfigOverride.config("database.url", POSTGRES::getJdbcUrl),
            ConfigOverride.config("database.user", POSTGRES::getUsername),
            ConfigOverride.config("database.password", POSTGRES::getPassword),
            ConfigOverride.config("redis.host", REDIS::getHost),
            ConfigOverride.config("redis.port", () -> String.valueOf(REDIS.getFirstMappedPort())));

    @Test
    void migrationsCreateTablesAndOwner() throws SQLException {
        assertThat(queryLong("SELECT count(*) FROM flyway_schema_history WHERE success")).isEqualTo(2);
        assertThat(queryLong("SELECT count(*) FROM players WHERE name = 'owner' AND game_id IS NULL")).isEqualTo(1);
    }

    @Test
    void fullGameFlow() throws SQLException {
        long alice = createPlayer("alice");
        long bob = createPlayer("bob");
        long game = id(post(client("/api/v1/games").queryParam("playerId", alice)));
        assertThat(put("/api/v1/games/" + game + "/players/" + bob).getStatus()).isEqualTo(204);

        assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);
        assertThat(post("/api/v1/games/" + game + "/shuffle").getStatus()).isEqualTo(204);
        assertThat(deal(game, alice, 5)).isEqualTo(5);
        assertThat(deal(game, bob, 3)).isEqualTo(3);

        List<String> aliceCards = cards(game, alice);
        List<String> bobCards = cards(game, bob);
        assertThat(aliceCards).hasSize(5).doesNotHaveDuplicates().doesNotContainAnyElementsOf(bobCards);
        assertThat(bobCards).hasSize(3).doesNotHaveDuplicates();

        assertThat(sum(get("/api/v1/games/" + game + "/cards/undealtPerSuit"))).isEqualTo(Card.DECK_SIZE - 8);
        JsonNode perValue = get("/api/v1/games/" + game + "/cards/undealtPerSuitAndValue");
        int undealtByValue = 0;
        for (JsonNode suit : perValue) {
            assertThat(suit.size()).isEqualTo(Card.RANKS_PER_SUIT);
            undealtByValue += sum(suit);
        }
        assertThat(undealtByValue).isEqualTo(Card.DECK_SIZE - 8);

        JsonNode leaderboard = get("/api/v1/games/" + game + "/leaderboard");
        assertThat(leaderboard.size()).isEqualTo(2);
        assertThat(leaderboard.get(0).get("totalValue").asInt())
                .isGreaterThanOrEqualTo(leaderboard.get(1).get("totalValue").asInt());

        Response removed = client("/api/v1/games/" + game + "/players/" + bob).request().delete();
        assertThat(removed.getStatus()).isEqualTo(204);
        assertThat(sum(get("/api/v1/games/" + game + "/cards/undealtPerSuit"))).isEqualTo(Card.DECK_SIZE - 5);

        assertThat(post("/api/v1/games/" + game + "/end").getStatus()).isEqualTo(204);
        assertThat(queryLong("SELECT count(*) FROM games_played WHERE game_id = " + game)).isEqualTo(1);
        assertThat(queryLong("SELECT number_of_cards FROM games_played WHERE game_id = " + game
                + " AND player_id = " + alice)).isEqualTo(5);
        assertThat(queryLong("SELECT count(*) FROM players WHERE game_id = " + game)).isZero();
        assertThat(queryLong("SELECT count(*) FROM cards WHERE game_id = " + game + " AND is_active")).isZero();
        assertThat(queryLong("SELECT count(*) FROM cards WHERE game_id = " + game)).isEqualTo(Card.DECK_SIZE);
        assertError(client("/api/v1/games/" + game + "/leaderboard").request().get(),
                409, "Game " + game + " is not active");
    }

    @Test
    void playerCanOnlyBeInOneActiveGame() {
        long carol = createPlayer("carol");
        id(post(client("/api/v1/games").queryParam("playerId", carol)));
        long other = id(post("/api/v1/games"));

        assertError(put("/api/v1/games/" + other + "/players/" + carol),
                409, "Player " + carol + " is already in an active game");
        assertError(post(client("/api/v1/games").queryParam("playerId", carol)),
                409, "Player " + carol + " is already in an active game");
    }

    @Test
    void addingAPlayerTwiceIsSafe() {
        long erin = createPlayer("erin");
        long game = id(post("/api/v1/games"));
        assertThat(put("/api/v1/games/" + game + "/players/" + erin).getStatus()).isEqualTo(204);
        assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);
        assertThat(deal(game, erin, 2)).isEqualTo(2);

        assertThat(put("/api/v1/games/" + game + "/players/" + erin).getStatus()).isEqualTo(204);

        assertThat(cards(game, erin)).hasSize(2);
    }

    @Test
    void cardLimitAndPartialDeal() {
        int maxCards = APP.getConfiguration().getMaxCardsPerGame();
        int decksThatFit = maxCards / Card.DECK_SIZE;
        long dave = createPlayer("dave");
        long game = id(post(client("/api/v1/games").queryParam("playerId", dave)));
        for (int i = 0; i < decksThatFit; i++) {
            assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);
        }
        assertError(post("/api/v1/games/" + game + "/decks"),
                409, "Game " + game + " would exceed " + maxCards + " cards");

        int cardsInShoe = decksThatFit * Card.DECK_SIZE;
        assertThat(deal(game, dave, cardsInShoe + 1)).isEqualTo(cardsInShoe);
        assertThat(deal(game, dave, 1)).isZero();
    }

    @Test
    void concurrentDealsNeverDealTheSameCard() throws Exception {
        long game = id(post("/api/v1/games"));
        List<Long> players = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            long player = createPlayer("concurrent-" + i);
            assertThat(put("/api/v1/games/" + game + "/players/" + player).getStatus()).isEqualTo(204);
            players.add(player);
        }
        assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);

        // One single-card deal per card in the deck, sent from 8 threads at once and spread over the players.
        // Without the row lock, two deals could take the same card or overwrite each other's changes.
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> deals = new ArrayList<>();
            for (int i = 0; i < Card.DECK_SIZE; i++) {
                long player = players.get(i % players.size());
                deals.add(pool.submit(() -> deal(game, player, 1)));
            }
            for (Future<Integer> dealt : deals) {
                assertThat(dealt.get()).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }

        List<String> allDealt = new ArrayList<>();
        for (long player : players) {
            allDealt.addAll(cards(game, player));
        }
        assertThat(allDealt).containsExactlyInAnyOrderElementsOf(Card.deck());
        assertThat(sum(get("/api/v1/games/" + game + "/cards/undealtPerSuit"))).isZero();
    }

    @Test
    void aLostShoeOrderIsRebuiltOnTheNextDeal() {
        long frank = createPlayer("frank");
        long game = id(post(client("/api/v1/games").queryParam("playerId", frank)));
        assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);
        assertThat(post("/api/v1/games/" + game + "/shuffle").getStatus()).isEqualTo(204);
        assertThat(deal(game, frank, 2)).isEqualTo(2);

        try (JedisPooled redis = new JedisPooled(REDIS.getHost(), REDIS.getFirstMappedPort())) {
            redis.flushAll();
        }

        assertThat(deal(game, frank, 3)).isEqualTo(3);
        assertThat(cards(game, frank)).hasSize(5).doesNotHaveDuplicates();
        assertThat(sum(get("/api/v1/games/" + game + "/cards/undealtPerSuit"))).isEqualTo(Card.DECK_SIZE - 5);
    }

    @Test
    void aShoeOrderThatDisagreesWithTheDatabaseIsRebuiltBeforeDealing() {
        long grace = createPlayer("grace");
        long game = id(post(client("/api/v1/games").queryParam("playerId", grace)));
        assertThat(post("/api/v1/games/" + game + "/decks").getStatus()).isEqualTo(204);
        assertThat(post("/api/v1/games/" + game + "/shuffle").getStatus()).isEqualTo(204);

        // Recreate what failed transactions leave behind: Redis recorded their new shoe version, then lost ids
        // from the order (a rolled-back deal) and gained an id that is not an undealt card (a rolled-back add),
        // while the database rolled back to the previous version.
        try (JedisPooled redis = new JedisPooled(REDIS.getHost(), REDIS.getFirstMappedPort())) {
            String key = "game:" + game + ":shoe";
            redis.incr(key + "-version");
            redis.lpop(key, 2);
            redis.lpush(key, String.valueOf(Long.MAX_VALUE));
        }

        assertThat(deal(game, grace, Card.DECK_SIZE)).isEqualTo(Card.DECK_SIZE);
        assertThat(cards(game, grace)).containsExactlyInAnyOrderElementsOf(Card.deck());
        assertThat(sum(get("/api/v1/games/" + game + "/cards/undealtPerSuit"))).isZero();
    }

    @Test
    void missingGameIs404() {
        assertError(post("/api/v1/games/" + Long.MAX_VALUE + "/decks"), 404, "Game " + Long.MAX_VALUE + " not found");
    }

    @Test
    void validationMessagesAreInEnglish() {
        // Checks the validator wiring in CardGameApplication.initialize, which unit tests don't go through.
        assertError(post("/api/v1/players"), 400, "name must not be blank");
    }

    private long createPlayer(String name) {
        return id(post(client("/api/v1/players").queryParam("name", name)));
    }

    private int deal(long game, long player, int count) {
        Response response = post(client("/api/v1/games/" + game + "/players/" + player + "/deal").queryParam("count", count));
        assertThat(response.getStatus()).isEqualTo(200);
        return response.readEntity(Integer.class);
    }

    private List<String> cards(long game, long player) {
        List<String> cards = new ArrayList<>();
        get("/api/v1/games/" + game + "/players/" + player + "/cards").forEach(card -> cards.add(card.asText()));
        return cards;
    }

    private static long id(Response response) {
        assertThat(response.getStatus()).isEqualTo(200);
        return response.readEntity(Long.class);
    }

    private static void assertError(Response response, int status, String message) {
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.readEntity(JsonNode.class).get("message").asText()).isEqualTo(message);
    }

    private static int sum(JsonNode counts) {
        int total = 0;
        for (JsonNode count : counts) {
            total += count.asInt();
        }
        return total;
    }

    private static Response post(String path) {
        return post(client(path));
    }

    private static Response post(WebTarget target) {
        return target.request().post(Entity.text(""));
    }

    private static Response put(String path) {
        return client(path).request().put(Entity.text(""));
    }

    private static JsonNode get(String path) {
        return client(path).request().get(JsonNode.class);
    }

    private static WebTarget client(String path) {
        return APP.client().target("http://localhost:" + APP.getLocalPort() + path);
    }

    private static long queryLong(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
