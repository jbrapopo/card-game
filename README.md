# Card Game

A REST API for a multiplayer card game, built with Java 21, Dropwizard, JDBI, PostgreSQL and Redis.

## Project Design & Development
I used AI assistance in the design of this project as well as AI-generated code in the development (Claude Code).

I started by writing a high-level design document without AI assistance: I identified entities (cards, decks, games, players, games_played), functional requirements, and a REST API design.

I was concerned about how cards would be handled: the idea was that the cards table, in a relational database, would hold all cards from all games, which would become a huge table, and potentially could have write latency during traffic spikes. The biggest write latency would be when we're shuffling, because we have to store a shuffle order in the DB and rewrite every card record in the shoe when we shuffle. To avoid this, I store the shuffle order in hot storage (redis), and the card table is thus written less frequently. The biggest writes would be when dealing to game players.

I used AI (Claude) to evaluate my design proposal at this point: Claude suggested not using two data sources because of atomicity concerns in the event of a redis crash. I decided that it was not of critical importance to ensure consistency on the shuffle order, and decided to keep my current approach. I accepted some minor suggestions for changes to my API contracts.

I then decided on a tech stack for the project - using Java and Dropwizard because I wanted a lightweight and easy to follow codebase. I specified a Java class structure to use with a Resource-Service-DAO division, and wrote method headers for each method. I put all of my specifications into `card_game_service_specification.md` to use as guidelines for generative AI to help build the project, with a goal of leaving as little ambiguity as possible.  Lastly, I specified where I wanted to implement unit and integration testing.

I used Claude code to build the project and walked through the code generation step by step. I sought to steer the AI away from overengineering the project and suggested improvements at every step of the implementation.

Future improvements: 
- address the consistency concerns with potential redis failures
- implement endpoint authentication
- move the entire game (cards) data to redis to avoid frequent DB writes on smaller card movements, and use DB only for game history logs, user data



## Requirements

- Java 21 and Maven 3.9+ (to build and test)
- Docker, or a compatible runtime such as OrbStack (for PostgreSQL, Redis and the integration tests)

## Running the app

### With Docker Compose (simplest)

Starts PostgreSQL, Redis and the app together:

```sh
docker compose up --build
```

The API is then at `http://localhost:8080`. Stop it with `Ctrl+C`, then `docker compose down`.

### Locally with Maven

Start only PostgreSQL and Redis in Docker, then run the app from the build:

```sh
docker compose up -d postgres redis
mvn package
java -jar target/card-game-1.0.0.jar server config.yml
```

Database migrations run automatically when the app starts. The connections can be changed with the
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `REDIS_HOST` and `REDIS_PORT` environment variables (see `config.yml`).

### Trying it out

```sh
curl -X POST "localhost:8080/api/v1/players?name=alice"            # creates a player: {"id":2}
curl -X POST "localhost:8080/api/v1/games?playerId=2"              # creates a game with that player: {"id":1}
curl -X POST "localhost:8080/api/v1/games/1/decks"                 # adds a deck to the shoe
curl -X POST "localhost:8080/api/v1/games/1/shuffle"               # shuffles the shoe
curl -X POST "localhost:8080/api/v1/games/1/players/2/deal?count=5" # {"cards":[{"suit":"spades","value":7},...]}
curl "localhost:8080/api/v1/games/1/players/2/cards"
curl "localhost:8080/api/v1/games/1/leaderboard"
```

Use the ids returned by the create requests; the ones above assume a fresh database.

## Testing

Unit tests (no database needed):

```sh
mvn test
```

Unit tests plus integration tests. The integration tests start the full app against real PostgreSQL and
Redis containers using Testcontainers, so Docker or OrbStack must be running:

```sh
mvn verify
```