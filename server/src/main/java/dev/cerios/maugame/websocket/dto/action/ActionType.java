package dev.cerios.maugame.websocket.dto.action;

/**
 * Value of the {@code type} field of every action sent to the client.
 */
public enum ActionType {
    REGISTER_PLAYER,
    PLAY_CARD,
    DRAW,
    HIDDEN_DRAW,
    PASS,
    PLAYER_SHIFT,
    START_GAME,
    END_GAME,
    PLAYER_RANK,
    PLAYERS,
    START_PILE,
    REMOVE_PLAYER,
    DISQUALIFIED,
    READY,
    UNREADY,
    DESTROY,
    LEADER
}
