# Reconnect: unfinished feature

Status: **parked**. A player can reconnect to a running game, but they get no game state back. The
code is marked with `TODO(reconnect)` comments that point here.

## How it works today

1. The client opens `/game?user=<name>&reconnect=true` with the `playerId` cookie.
2. `GameRegisterInterceptor` (`ReconnectData` case) sets the `reconnect` session attribute and calls
   `GameService.reconnectPlayer`. That method checks that the game and the player exist and that the username
   matches. If they don't, it drops the player (`PlayerStore.removePlayerById`) and rejects the handshake.
3. `GameHandler.afterConnectionEstablished` registers the new session with `PlayerStore.registerReplaceSession`
   and publishes a `ReconnectEvent`.
4. `GameService.reconnected` sends the `SERVER_MESSAGE` `RECONNECT` to the other human players of the game.

Reconnect only works in a **running** game:

- The engine refuses to remove a player from a running game, so on disconnect the player keeps their seat.
  `GameService.disconnectPlayer` sends `DISCONNECT` to the others, and the engine's turn timeout plays for the
  absent player.
- In the lobby and finish states, the player is removed from the game when their session closes, so a later
  reconnect fails with "Game not found".

## What is missing

### 1. Send the game state to the reconnecting player

The engine has the snapshot ready, `Game.getCurrentState()`:

- It builds the actions without publishing them (`GameCore.getCurrentState`).
- **Running:** `PlayersAction`, `StartAction`, `StartPileAction`, a `DrawAction` per player with their full
  hand, `PlayerShiftAction`, `SendRankAction`.
- **Lobby:** `PlayerLobbyState.getCurrentState()` gives `PlayersAction` and `ReadyAction` for each ready
  player. The leader is not an action any more, so the server has to add the `LEADER` message itself.
- **Finish:** an empty list.

Nothing calls it yet. The old `game.sendCurrentStateTo(playerId)` call in `GameHandler` was removed with the
engine refactor.

The snapshot must go **only to the reconnecting player**, with the usual draw masking: their own hand in
full, the others as a card count. `ActionDispatcher` already does both, so the simplest delivery is:

```java
game.getCurrentState().

forEach(action ->actionDispatcher.

accept(action, List.of(playerId)));
```

### 2. Close the ordering gap

A live action can be published between taking the snapshot and enqueuing it. The reconnecting player would then
get it before or after a state it doesn't match.

- `Game.getCurrentState()` takes the game's read lock, and the engine publishes actions under the write lock.
- So the fix is to enqueue the snapshot while the read lock is still held. For example, add an engine method
  that hands the snapshot to a callback inside the lock.
- Then enable live delivery for the new session after the snapshot is enqueued.

### 3. Old session closing after the reconnect

`PlayerStore.registerReplaceSession` adds the new session but leaves the old session's entry in
`sessionToPlayer`. If the old session closes only after the reconnect (for example a TCP timeout noticed late):

- `GameService.disconnectPlayer` → `PlayerStore.removePlayerBySession(oldSessionId)` finds the player;
- it then removes and closes the **new** session from `playerToSession`;
- and the others get `DISCONNECT` after `RECONNECT`.

The fix is to drop the old session's mapping (and close the old session) in `registerReplaceSession`. Then the
old session's close event finds no player.

### 4. Lobby and finish states (decide)

Decide whether a player should be able to come back to the lobby or finish state, for example within a grace
period, instead of being removed as soon as the session closes. Today they can't.

## Tests

`IntegrationGameTest.whenPlayerReconnects_thenShouldReceiveMultipleActions` expects the state snapshot after a
reconnect. It is `@Disabled` until item 1 is done.

`whenPlayerDisconnectsFromRunningGameAndProvidesPlayerIdInNewConnection_thenShouldBeReconnected` covers the
`DISCONNECT`/`RECONNECT` messages and stays enabled. Its reconnecting client uses a plain `handshake(...)`
instead of `handshakeWithCatch(...)`, because it no longer receives a first message. Switch it back once the
snapshot is sent.
