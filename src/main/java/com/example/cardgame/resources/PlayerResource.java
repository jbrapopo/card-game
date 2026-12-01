package com.example.cardgame.resources;

import com.example.cardgame.resources.responses.CreatePlayerResponse;
import com.example.cardgame.service.PlayerService;
import jakarta.validation.constraints.NotBlank;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/players")
@Produces(MediaType.APPLICATION_JSON)
public class PlayerResource {
    private final PlayerService players;

    public PlayerResource(PlayerService players) {
        this.players = players;
    }

    @POST
    public CreatePlayerResponse create(@QueryParam("name") @NotBlank String name) {
        return new CreatePlayerResponse(players.createPlayer(name));
    }
}
