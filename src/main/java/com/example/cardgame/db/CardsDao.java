package com.example.cardgame.db;

import com.example.cardgame.core.Card;
import com.example.cardgame.core.LeaderboardEntry;
import com.example.cardgame.core.Suit;
import org.jdbi.v3.core.mapper.RowMapper;
import org.jdbi.v3.core.statement.StatementContext;
import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.customizer.BindList;
import org.jdbi.v3.sqlobject.statement.GetGeneratedKeys;
import org.jdbi.v3.sqlobject.statement.SqlBatch;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;
import org.jdbi.v3.sqlobject.statement.UseRowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** The cards table. Only active cards (games that have not ended) are read or changed. */
public interface CardsDao {

    /** Undealt cards of one suit and value, and how many of them there are. */
    record CardCount(Suit suit, int value, int count) {
    }

    /** Inserts cards into a game's shoe and returns their ids, in the same order. */
    @SqlBatch("INSERT INTO cards (game_id, suit, value) VALUES (:gameId, :suit, :value)")
    @GetGeneratedKeys("id")
    long[] insert(@Bind("gameId") long gameId, @Bind("suit") List<String> suits, @Bind("value") List<Integer> values);

    @SqlQuery("SELECT count(*) FROM cards WHERE game_id = :gameId AND is_active")
    int countInGame(@Bind("gameId") long gameId);

    @SqlQuery("SELECT id FROM cards WHERE game_id = :gameId AND player_id IS NULL AND is_active ORDER BY id")
    List<Long> undealtIds(@Bind("gameId") long gameId);

    @SqlQuery("SELECT id FROM cards WHERE game_id = :gameId AND player_id = :playerId AND is_active ORDER BY id")
    List<Long> handIds(@Bind("gameId") long gameId, @Bind("playerId") long playerId);

    @SqlQuery("SELECT suit, value FROM cards WHERE game_id = :gameId AND player_id = :playerId AND is_active "
            + "ORDER BY updated_at, id")
    @UseRowMapper(CardMapper.class)
    List<Card> hand(@Bind("gameId") long gameId, @Bind("playerId") long playerId);

    /** Gives the player those of the cards that are still undealt, and returns the cards it gave. */
    @SqlQuery("UPDATE cards SET player_id = :playerId, updated_at = now() "
            + "WHERE id IN (<ids>) AND game_id = :gameId AND player_id IS NULL AND is_active RETURNING suit, value")
    @UseRowMapper(CardMapper.class)
    List<Card> deal(@Bind("gameId") long gameId, @Bind("playerId") long playerId, @BindList("ids") List<Long> ids);

    @SqlUpdate("UPDATE cards SET player_id = NULL, updated_at = now() "
            + "WHERE game_id = :gameId AND player_id = :playerId AND is_active")
    int returnToShoe(@Bind("gameId") long gameId, @Bind("playerId") long playerId);

    @SqlQuery("SELECT suit, value, count(*) AS count FROM cards "
            + "WHERE game_id = :gameId AND player_id IS NULL AND is_active GROUP BY suit, value")
    @UseRowMapper(CardCountMapper.class)
    List<CardCount> undealtCounts(@Bind("gameId") long gameId);

    /** Every player in the game, including those with no cards, sorted by total card value, highest first. */
    @SqlQuery("SELECT p.id AS player_id, count(c.id) AS number_of_cards, coalesce(sum(c.value), 0) AS total_value "
            + "FROM players p LEFT JOIN cards c ON c.player_id = p.id AND c.game_id = :gameId AND c.is_active "
            + "WHERE p.game_id = :gameId GROUP BY p.id ORDER BY total_value DESC")
    @UseRowMapper(LeaderboardMapper.class)
    List<LeaderboardEntry> leaderboard(@Bind("gameId") long gameId);

    @SqlUpdate("UPDATE cards SET is_active = FALSE, updated_at = now() WHERE game_id = :gameId AND is_active")
    void deactivate(@Bind("gameId") long gameId);

    class CardMapper implements RowMapper<Card> {
        @Override
        public Card map(ResultSet rs, StatementContext ctx) throws SQLException {
            return new Card(Suit.fromLetter(rs.getString("suit").charAt(0)), rs.getInt("value"));
        }
    }

    class CardCountMapper implements RowMapper<CardCount> {
        @Override
        public CardCount map(ResultSet rs, StatementContext ctx) throws SQLException {
            return new CardCount(Suit.fromLetter(rs.getString("suit").charAt(0)), rs.getInt("value"), rs.getInt("count"));
        }
    }

    class LeaderboardMapper implements RowMapper<LeaderboardEntry> {
        @Override
        public LeaderboardEntry map(ResultSet rs, StatementContext ctx) throws SQLException {
            return new LeaderboardEntry(rs.getLong("player_id"), rs.getInt("number_of_cards"), rs.getInt("total_value"));
        }
    }
}
