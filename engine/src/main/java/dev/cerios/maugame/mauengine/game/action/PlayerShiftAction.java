package dev.cerios.maugame.mauengine.game.action;

import dev.cerios.maugame.mauengine.player.Player;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

@RequiredArgsConstructor
@Getter
@ToString
@EqualsAndHashCode
public final class PlayerShiftAction implements Action {

    private final Player player;
    @EqualsAndHashCode.Exclude
    private final long expireAtMs;

    @Override
    public ActionType getType() {
        return ActionType.PLAYER_SHIFT;
    }
}
