package com.example.cardgame.resources;

import com.example.cardgame.resources.responses.CreateGameResponse;
import com.example.cardgame.service.GameService;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/games")
@Produces(MediaType.APPLICATION_JSON)
public class GameResource {
    private final GameService games;

    public GameResource(GameService games) {
        this.games = games;
    }

    @POST
    public CreateGameResponse create(@QueryParam("playerId") @Positive Long playerId) {
        return new CreateGameResponse(games.createGame(playerId));
    }

    @POST
    @Path("/{gameId}/end")
    public void end(@PathParam("gameId") @Positive long gameId) {
        games.endGame(gameId);
    }

    @PUT
    @Path("/{gameId}/players/{playerId}")
    public void addPlayer(@PathParam("gameId") @Positive long gameId, @PathParam("playerId") @Positive long playerId) {
        games.addPlayerToGame(gameId, playerId);
    }

    @DELETE
    @Path("/{gameId}/players/{playerId}")
    public void removePlayer(@PathParam("gameId") @Positive long gameId, @PathParam("playerId") @Positive long playerId) {
        games.removePlayerFromGame(gameId, playerId);
    }
}
