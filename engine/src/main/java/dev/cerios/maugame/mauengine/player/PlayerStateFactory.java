package dev.cerios.maugame.mauengine.player;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.function.Consumer;

@RequiredArgsConstructor
public class PlayerStateFactory {
    @Getter
    private final UUID gameId;
    private final int minPlayers;
    private final int maxPlayers;
    private final Random random;
    private final ReadWriteLock globalLock;
    private final long turnTimeoutMs;
    private final long npcIntervalSeconds;

    public PlayerRunningState createRunningState(
        Collection<Player> players,
        Map<String, Integer> scores,
        Consumer<Collection<Player>> stateSwitcher,
        Consumer<NpcPlayer> npcListener,
        ActionPublisher actionPublisher
    ) {
        return new PlayerRunningState(
            gameId,
            random,
            players,
            scores,
            turnTimeoutMs,
            stateSwitcher,
            globalLock,
            actionPublisher,
            npcListener,
            npcIntervalSeconds
        );
    }

    public PlayerLobbyState createLobbyState(
        Consumer<Collection<Player>> stateSwitcher,
        ActionPublisher actionPublisher
    ) {
        return new PlayerLobbyState(
            minPlayers,
            maxPlayers,
            gameId,
            stateSwitcher,
            actionPublisher
        );
    }

    public PlayerFinishState createFinishState(
        Collection<Player> players,
        Consumer<Collection<Player>> stateSwitcher,
        ActionPublisher actionPublisher
    ) {
        return new PlayerFinishState(
            players,
            minPlayers,
            gameId,
            actionPublisher,
            stateSwitcher
        );
    }
}
