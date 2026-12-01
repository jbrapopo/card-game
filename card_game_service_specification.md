# Card Game Service Specification

## Stack & Runtime
* Java 21, Dropwizard 5.0.2, PostgreSQL 16 (JDBI 3, Flyway), Redis 7 (Jedis).
* Dockerized with Dockerfile and docker-compose.yml (app, postgres, redis).
* Keep implementation lightweight, concise, easy to read, and strictly scoped to this spec. Do not overengineer or add unrequested features.

## Naming & Entities
* Enums:
  * suit: hearts, diamonds, clubs, spades
* players: id, name, game_id (nullable; at most one active game per player), created_at, updated_at.
* games: id, created_at, ended_at (nullable; null while active), updated_at.
* cards: id, suit (H, D, C, S), value (1..13), player_id (nullable; null while in the shoe), game_id, created_at, updated_at, is_active (false once the game ends).
* games_played: game_id, player_id, number_of_cards.
* Card code: rank (A, 2..10, J, Q, K) followed by suit letter (H, D, C, S), e.g. AH, 10S, KD. Value 1..13 (ace=1, jack=11, queen=12, king=13).
* API paths, parameters, and JSON fields use camelCase; database columns use snake_case.

## Flyway Migrations
* Run automatically on startup in CardGameApplication.
* V1__create_tables.sql: create players, games, and cards with primary keys, and games_played without a primary key; no foreign keys (to allow sharding); index lookup columns: players(game_id), cards(game_id, player_id) for active cards.
* V2__seed_default_owner.sql: insert default owner player with game_id null.

## Package Structure (com.example.cardgame)
* CardGameApplication, CardGameConfiguration
* core: domain models, enums, card code parsing, shuffle algorithm
* db: PlayersDao, GamesDao, GamesPlayedDao, CardsDao, ShoeOrder (Redis list of card ids in shoe order)
* service: PlayerService, GameService, CardService, Shoe (shoe helper shared by the services)
* exceptions: ResourceNotFoundException, ConflictException
* resources: PlayerResource, GameResource, CardResource, LeaderboardResource (query and path parameters, plain return values, and an error response DTO)

## Persistence & Concurrency
* Store all card and game state in PostgreSQL using JDBI; store only the shoe's shuffle order in Redis.
* Use row-level locking on the game row (SELECT ... FOR UPDATE) where necessary so changes never conflict or leave partial updates.
* Decks cannot be removed once added. Hand order does not matter; shuffle order matters.
* Configurable max_cards_per_game (default 8 decks/416).
* Deactivate a game's cards (is_active false) and delete its shoe order when a game completes.

## Validation & Errors
* Validate request shape, required fields, positive IDs, and positive deal counts in the resource layer (400), with validation messages always in English. Validate domain/state rules in the service layer.
* Throw domain/state exceptions in services for missing entities (404), active game conflicts, inactive games, or card limit reached (409), and invalid membership (409), mapped to HTTP status codes at the resource/exception-mapper layer.
* Auth, TLS, and rate limiting are out of scope.

## Service Methods
* PlayerService:
  * long createPlayer(String name): create a player with no active game and return its id.
* GameService:
  * long createGame(Long initialPlayerId): verify optional player has no active game, create an active game, assign initialPlayerId if given, and return the game id.
  * void addPlayerToGame(long gameId, long playerId): lock game row, check game is active, do nothing if the player is already in this game, otherwise check player is free and update players.game_id.
  * int removePlayerFromGame(long gameId, long playerId): in a transaction locking the game row, clear players.game_id, return the player's held cards to the shoe (clear their player_id and append their ids to the end of the shoe order), and return returned card count.
  * void endGame(long gameId): in a transaction locking the game row, read held card counts per player, write games_played, set ended_at, clear players.game_id, deactivate the game's cards, and delete the shoe order.
  * List<LeaderboardEntry> getLeaderboard(long gameId): check active game, compute held card counts and value sums in SQL, and return entries (playerId, numberOfCards, totalValue) sorted descending by total value.
* CardService:
  * void addDeck(long gameId): in a transaction locking the game row, check max_cards_per_game would not be exceeded (counting all of the game's cards), insert 52 cards (suit x 1..13), and append their ids to the end of the shoe order.
  * void shuffleShoe(long gameId): in a transaction locking the game row, shuffle the undealt card ids from PostgreSQL in Java, and replace the shoe order.
  * int dealCards(long gameId, long playerId, int count): in a transaction locking the game row, take up to count card ids from the front of the shoe order, assign them to the player, and return the number of cards dealt.
  * List<String> getPlayerCards(long gameId, long playerId): return card codes held by playerId in gameId.
  * Map<Suit, Integer> getUndealtPerSuit(long gameId): compute undealt card counts per suit from the cards table
  * Map<Suit, Map<Integer, Integer>> getUndealtPerSuitAndValue(long gameId): compute undealt card counts per suit and value (1..13) from the cards table

## REST Endpoints (/api/v1)
* POST /api/v1/players?name=: create player (return id).
* POST /api/v1/games?playerId=: create active game (optional playerId -> return id).
* POST /api/v1/games/{gameId}/end: complete active game (no response body).
* POST /api/v1/games/{gameId}/decks: add 52 cards (409 if max_cards_per_game exceeded; no response body).
* POST /api/v1/games/{gameId}/shuffle: shuffle undealt cards (no response body).
* PUT /api/v1/games/{gameId}/players/{playerId}: add player to game (no change if already in this game; 409 if in another active game; no response body).
* DELETE /api/v1/games/{gameId}/players/{playerId}: remove player from game (no response body).
* POST /api/v1/games/{gameId}/players/{playerId}/deal?count=: deal up to count cards, return number of cards dealt.
* GET /api/v1/games/{gameId}/players/{playerId}/cards: return player's card codes.
* GET /api/v1/games/{gameId}/leaderboard: return leaderboard ranked descending by totalValue.
* GET /api/v1/games/{gameId}/cards/undealtPerSuit: return summary.
* GET /api/v1/games/{gameId}/cards/undealtPerSuitAndValue: return summary.

## Tests
* Service unit tests (PlayerServiceTest, GameServiceTest, CardServiceTest): mock DAOs and ShoeOrder (no DB or Redis connections). Cover happy paths for all service methods plus single-game conflict, card limit, player removal card return, and partial deals.
* Resource unit tests: mock services to check 400 validation and 404/409 exception mapping.
* Integration tests: run with real PostgreSQL and Redis to verify V1/V2 Flyway setup (including owner) and end-to-end HTTP flows.