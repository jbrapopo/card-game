package com.example.cardgame.resources;

import com.example.cardgame.core.LeaderboardEntry;
import com.example.cardgame.service.GameService;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/api/v1/games")
@Produces(MediaType.APPLICATION_JSON)
public class LeaderboardResource {
    private final GameService games;

    public LeaderboardResource(GameService games) {
        this.games = games;
    }

    @GET
    @Path("/{gameId}/leaderboard")
    public List<LeaderboardEntry> leaderboard(@PathParam("gameId") @Positive long gameId) {
        return games.getLeaderboard(gameId);
    }
}
