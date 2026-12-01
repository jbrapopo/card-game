package com.example.cardgame.resources.responses;

public record ErrorResponse(int code, String message) implements ApiResponse {
}
