package dev.cerios.maugame.mauengine.player;

import dev.cerios.maugame.mauengine.exception.GameException;

import java.util.Collection;

public interface PlayerStorage {
    Player registerPlayer(String username) throws GameException;

    void removePlayer(String playerId);

    Player getPlayer(String playerId) throws GameException;

    Collection<Player> getPlayers();
}
