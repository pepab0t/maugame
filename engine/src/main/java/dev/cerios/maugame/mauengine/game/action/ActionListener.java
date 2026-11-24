package dev.cerios.maugame.mauengine.game.action;

import java.util.List;

@FunctionalInterface
public interface ActionListener {

    /**
     * @param action       action published by the game
     * @param recipientIds copy of ids of the players that should receive the action
     */
    void accept(Action action, List<String> recipientIds);
}
