package dev.cerios.maugame.mauengine.game.action;

import dev.cerios.maugame.mauengine.card.Card;
import dev.cerios.maugame.mauengine.game.GamePlayer;

import java.util.List;

public record DrawAction(GamePlayer player, List<Card> cardsDrawn) implements Action {
    @Override
    public ActionType getType() {
        return ActionType.DRAW;
    }
}
