package com.example.cardgame.service;

import com.example.cardgame.db.Database;

public class PlayerService {
    private final Database db;

    public PlayerService(Database db) {
        this.db = db;
    }

    public long createPlayer(String name) {
        return db.withDaos(d -> d.players().insert(name.strip()));
    }
}
