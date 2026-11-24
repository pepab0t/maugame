package dev.cerios.maugame.mauengine.game.action;

import dev.cerios.maugame.mauengine.game.GamePlayer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public final class DisqualifiedAction implements Action {

    private final String message;
    private final GamePlayer player;

    public DisqualifiedAction(GamePlayer player) {
        this.message = "";
        this.player = player;
    }

    @Override
    public ActionType getType() {
        return ActionType.DISQUALIFIED;
    }
}
