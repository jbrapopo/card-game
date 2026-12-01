package com.example.cardgame.resources.responses;

import com.example.cardgame.core.Card;

import java.util.List;

/** The cards just dealt, e.g. [{"suit": "hearts", "value": 1}]. */
public record DealResponse(List<Card> cards) implements ApiResponse {
}
