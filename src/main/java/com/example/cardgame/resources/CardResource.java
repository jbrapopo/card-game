package com.example.cardgame.resources;

import com.example.cardgame.core.Card;
import com.example.cardgame.core.Suit;
import com.example.cardgame.resources.responses.DealResponse;
import com.example.cardgame.service.CardService;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.List;
import java.util.Map;

@Path("/api/v1/games")
@Produces(MediaType.APPLICATION_JSON)
public class CardResource {
    private final CardService cards;

    public CardResource(CardService cards) {
        this.cards = cards;
    }

    @POST
    @Path("/{gameId}/decks")
    public void addDeck(@PathParam("gameId") @Positive long gameId) {
        cards.addDeck(gameId);
    }

    @POST
    @Path("/{gameId}/shuffle")
    public void shuffle(@PathParam("gameId") @Positive long gameId) {
        cards.shuffleShoe(gameId);
    }

    @POST
    @Path("/{gameId}/players/{playerId}/deal")
    public DealResponse deal(@PathParam("gameId") @Positive long gameId, @PathParam("playerId") @Positive long playerId,
                             @QueryParam("count") @NotNull @Positive Integer count) {
        return new DealResponse(cards.dealCards(gameId, playerId, count));
    }

    @GET
    @Path("/{gameId}/players/{playerId}/cards")
    public List<Card> playerCards(@PathParam("gameId") @Positive long gameId, @PathParam("playerId") @Positive long playerId) {
        return cards.getPlayerCards(gameId, playerId);
    }

    @GET
    @Path("/{gameId}/cards/undealtPerSuit")
    public Map<Suit, Integer> undealtPerSuit(@PathParam("gameId") @Positive long gameId) {
        return cards.getUndealtPerSuit(gameId);
    }

    @GET
    @Path("/{gameId}/cards/undealtPerSuitAndValue")
    public Map<Suit, Map<Integer, Integer>> undealtPerSuitAndValue(@PathParam("gameId") @Positive long gameId) {
        return cards.getUndealtPerSuitAndValue(gameId);
    }
}
