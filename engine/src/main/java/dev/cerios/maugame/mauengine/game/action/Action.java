package dev.cerios.maugame.mauengine.game.action;

public sealed interface Action permits
    DestroyAction,
    DisqualifiedAction,
    DrawAction,
    EndAction,
    LeaderAction,
    PassAction,
    PlayCardAction,
    PlayerShiftAction,
    PlayersAction,
    ReadyAction,
    RegisterAction,
    RemovePlayerAction,
    SendRankAction,
    StartAction,
    StartPileAction,
    UnreadyAction {
    ActionType getType();

    enum ActionType {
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
}
