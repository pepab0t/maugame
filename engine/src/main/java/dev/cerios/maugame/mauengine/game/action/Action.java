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
}
