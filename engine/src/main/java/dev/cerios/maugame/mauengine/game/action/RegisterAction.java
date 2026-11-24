package dev.cerios.maugame.mauengine.game.action;

import dev.cerios.maugame.mauengine.game.GamePlayer;

import java.util.UUID;

public record RegisterAction(UUID gameId, GamePlayer player) implements Action {
    @Override
    public ActionType getType() {
        return ActionType.REGISTER_PLAYER;
    }
}
