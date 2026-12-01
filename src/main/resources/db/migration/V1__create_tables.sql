CREATE TABLE games (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Incremented by every change to the shoe; Redis stores the version its shoe order matches.
    shoe_version BIGINT      NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at     TIMESTAMPTZ,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE players (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       TEXT        NOT NULL,
    game_id    BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX players_game_id_idx ON players (game_id);

-- One row per physical card. player_id is NULL while the card is in the shoe;
-- the shoe's order is kept in Redis. is_active becomes false when the game ends.
CREATE TABLE cards (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    suit       CHAR(1)     NOT NULL CHECK (suit IN ('H', 'D', 'C', 'S')),
    value      INTEGER     NOT NULL CHECK (value BETWEEN 1 AND 13),
    player_id  BIGINT,
    game_id    BIGINT      NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    is_active  BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE INDEX cards_active_game_player_idx ON cards (game_id, player_id) WHERE is_active;

CREATE TABLE games_played (
    game_id         BIGINT  NOT NULL,
    player_id       BIGINT  NOT NULL,
    number_of_cards INTEGER NOT NULL
);
