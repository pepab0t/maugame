# Server TODO: distribute the engine's global action stream

The engine no longer routes actions to individual players. `GameFactory.createGame(settings, ActionListener)`
publishes one global stream of what happened in the game. With each action it passes a copy of the ids of the
players that should receive it (`ActionListener.accept(action, recipientIds)`):

- by default, the human players currently in the game (NPCs are excluded);
- `DisqualifiedAction`: only the disqualified player;
- actions published with `ActionPublisher.publish(action, recipient)`: only that player (used for `PlayersAction`
  on registration).

The lobby leader is not an action. The engine reports it through a separate `LeaderListener`
(`GameFactory.createGame(settings, actionListener, leaderListener)`) with the same kind of recipients, and
`ActionDispatcher.dispatchLeader` sends it as the `LEADER` action DTO.

`ActionDispatcher` (the server's `ActionListener`) maps each action to its DTO and enqueues it per recipient.
It replaces the removed engine-side `publishActionToAll` / `publishActionExcludingPlayer` / `publishAction` and
`HiddenDrawAction`.

## Per-action routing

| Action                                                                                                                                                                | Recipients                                                                                  | Status                                                                                                                                                                                                                                         |
|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DrawAction(player, cards)`                                                                                                                                           | **Owner:** full draw with cards. **Everyone else:** hidden draw (`player`, `cards.size()`). | ✅ `ActionMapper.toVisibleDraw` / `toHiddenDraw` (type `HIDDEN_DRAW`, as on master). Still needed for the reconnect snapshot (see Reconnect).                                                                                                  |
| `RegisterAction(gameId, player)`                                                                                                                                      | Everyone                                                                                    | ✅ `isMe` is computed per recipient (`recipient == action.player()`).                                                                                                                                                                          |
| Lobby catch-up for a joining player                                                                                                                                   | Joiner only                                                                                 | ⚠️ Partial, see below.                                                                                                                                                                                                                         |
| `DisqualifiedAction(player)`                                                                                                                                          | **Only** `action.getPlayer()`                                                               | ✅ The engine targets the player by id; `MessageSender.enqueueAndRemove` sends it and then drops that player's session/storage, as on master.                                                                                                  |
| `RemovePlayerAction(player, recycledCards)`                                                                                                                           | Everyone **except** the removed player                                                      | ✅ Filtered in `ActionDispatcher`.                                                                                                                                                                                                             |
| `UnreadyAction` (on join)                                                                                                                                             | Everyone except the joiner                                                                  | ✅ `ActionPublisher.publishExcluding`, as on master.                                                                                                                                                                                           |
| `ReadyAction` for NPCs (on join)                                                                                                                                      | Joiner only                                                                                 | ✅ Targeted publish, as on master.                                                                                                                                                                                                             |
| `DestroyAction`                                                                                                                                                       | Everyone                                                                                    | ✅ `MessageSender.enqueueAndRemove` sends it and then drops each player's session/storage, as on master.                                                                                                                                       |
| Connection state (former `ActivateAction` / `DeactivateAction`)                                                                                                       | Other human players of the game                                                             | ✅ Not game actions any more. Sent by `GameService` as `SERVER_MESSAGE` `RECONNECT` when a reconnecting session opens (`ReconnectEvent` from `GameHandler`) and `DISCONNECT` when a session closes, also mid-game when the player stays in it. |
| `StartAction`, `StartPileAction`, `PlayCardAction`, `PassAction`, `PlayerShiftAction`, `SendRankAction`, `EndAction`, `ReadyAction`, `UnreadyAction`, `PlayersAction` | The engine's recipients                                                                     | ✅ Common `sendToAll(dto, recipientIds)`.                                                                                                                                                                                                      |

### Lobby catch-up

- [x] The joiner gets `PlayersAction` (all players in the lobby) right after `RegisterAction`, sent only to them.
- [x] The joiner learns which NPCs are ready: `ReadyAction` for every NPC is broadcast on each join.
- [x] The joiner learns the current leader: the `LeaderListener` announces the leader to everyone when the joiner
  becomes the leader, otherwise only to the joiner.
- [ ] Timing: these actions are published during registration, before the joiner's WebSocket session is
  registered. `MessageSender` waits up to `futureSessionTimeoutMs` (300 ms) for the session and drops the
  message if it doesn't arrive in time. Check that the handshake → `registerSession` path is fast enough, or
  send `game.getCurrentState()` to the joiner once their session is established.

## Reconnect

Parked as an unfinished feature, see [`../RECONNECT_TODO.md`](../RECONNECT_TODO.md) (state snapshot for the
reconnecting player, ordering gap, old session closing after the reconnect).

## Cross-cutting rules

- [x] **Never send to NPCs.** `ActionPublisherImpl` excludes `NpcPlayer` from the recipients.
- [x] **Keep server-side game membership.** No longer needed: the engine passes the recipients with every action,
  so the listener doesn't query `game.getAllPlayers()`. The `DisqualifiedAction` edge case (player already
  removed from the engine's list) is handled by targeting that player explicitly.
- [x] **Fan out synchronously, in stream order.** `ActionDispatcher` only maps and enqueues; the per-player queue
  in `MessageSender` keeps each player's order.
- [x] **Map to DTOs during the fan-out.** Each action is mapped inside `ActionDispatcher.accept`, once per action (or
  once per variant for register/draw).

## Code cleanup

- [x] Remove `HiddenDrawAction` from `MessageSender.mapAction` and `ActionMapper`; hidden draws are mapped from
  `DrawAction`.
- [x] Pass the routing listener to `gameFactory.createGame(mauSettings, dispatcher)` in `GameStorage` (both call
  sites).
- [x] `WinAction` / `LoseAction` removed from the engine and server; nothing published them. A player has won when
  their name is in `PLAYER_RANK` (`SendRankAction`), and the final result comes with `END_GAME`.
- [x] The `game.sendCurrentStateTo(...)` call is gone from `GameHandler`; delivering the snapshot is part of the
  parked reconnect work (see Reconnect).

## UI follow-up (`../ui`)

- [ ] `WIN` and `LOSE` are no longer sent. Derive "I won / I'm finished" from `PLAYER_RANK` (my name in the rank)
  and the final outcome from `END_GAME`.
