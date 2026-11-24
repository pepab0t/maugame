package dev.cerios.maugame.mauengine.game;

import java.util.UUID;

public interface GamePlayer {
    String getPlayerId();

    String getUsername();

    UUID getGameId();
}
