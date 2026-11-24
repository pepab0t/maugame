package dev.cerios.maugame.mauengine.player;

import java.util.UUID;

public class PlayerFactory {

    public static Player createNpcPlayer(String username, UUID gameId) {
        return new NpcPlayer(PlayerIdGenerator.generate(), username, gameId);
    }

    public static Player createPlayer(String username, UUID gameId) {
        return new Player(PlayerIdGenerator.generate(), username, gameId);
    }
}
