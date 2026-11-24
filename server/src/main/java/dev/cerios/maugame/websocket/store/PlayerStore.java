package dev.cerios.maugame.websocket.store;

import dev.cerios.maugame.mauengine.exception.NotSupportedOperation;
import dev.cerios.maugame.mauengine.game.Game;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.websocket.exception.MauTimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Component
@Slf4j
public class PlayerStore {

    private final Map<String, CompletableFuture<WebSocketSession>> playerToSession = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<GamePlayer>> sessionToPlayer = new ConcurrentHashMap<>();
    private final Map<String, Game> playerToGame = new ConcurrentHashMap<>();

    private final Map<String, PlayerConcurrentSources> playerLocks = new ConcurrentHashMap<>();

    private final long futureSessionTimeoutMs = 300;

    public WebSocketSession getSession(String playerId) {
        try {
            var sessionFuture = playerToSession.computeIfAbsent(playerId, k -> new CompletableFuture<>());
            return sessionFuture.get(futureSessionTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new MauTimeoutException("Not initialized in " + futureSessionTimeoutMs + " milliseconds.", e);
        }
    }

    public GamePlayer getPlayer(String sessionId) {
        var playerFuture = sessionToPlayer.computeIfAbsent(sessionId, __ -> new CompletableFuture<>());
        try {
            return playerFuture.get(futureSessionTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new MauTimeoutException(
                "session %s not initialized in %d milliseconds".formatted(sessionId, futureSessionTimeoutMs), e);
        }
    }

    public PlayerConcurrentSources getPlayerSources(String playerId) {
        return playerLocks.computeIfAbsent(playerId, ignore -> PlayerConcurrentSources.create());
    }

    private Optional<GamePlayer> dropSession(String sessionId) {
        var playerOpt = Optional.ofNullable(sessionToPlayer.remove(sessionId))
            .map(f -> f.getNow(null));

        var idOpt = playerOpt.map(GamePlayer::getPlayerId);
        idOpt.map(playerToSession::remove)
            .map(future -> future.getNow(null))
            .ifPresent(session -> suppressException(
                session::close,
                e -> log.debug("error when closing session", e)
            ));
        idOpt.ifPresent(playerLocks::remove);
        playerOpt.ifPresent(player -> log.info("Player {} disconnected.", player));
        return playerOpt;
    }

    public void registerSession(GamePlayer player, WebSocketSession session) {
        var sessionFuture = playerToSession.computeIfAbsent(player.getPlayerId(), _ -> new CompletableFuture<>());
        var playerFuture = sessionToPlayer.computeIfAbsent(session.getId(), _ -> new CompletableFuture<>());
        playerLocks.computeIfAbsent(player.getPlayerId(), _ -> PlayerConcurrentSources.create());
        sessionFuture.complete(session);
        playerFuture.complete(player);
        log.info("{} associated with session {}", player, session.getId());
    }

    // TODO(reconnect): the old session stays in sessionToPlayer; when it closes later it drops the new session
    //  (see RECONNECT_TODO.md)
    public void registerReplaceSession(GamePlayer player, WebSocketSession session) {
        playerToSession.put(player.getPlayerId(), CompletableFuture.completedFuture(session));
        sessionToPlayer.put(session.getId(), CompletableFuture.completedFuture(player));
        playerLocks.put(player.getPlayerId(), PlayerConcurrentSources.create());
    }

    public void registerGame(String playerId, Game game) {
        playerToGame.put(playerId, game);
    }

    public Optional<Game> getGame(String playerId) {
        return Optional.ofNullable(playerToGame.get(playerId));
    }

    /**
     * drop the session and remove its player from the game, if the game state allows it
     *
     * @param sessionId id of the closed session
     * @return <i>empty</i> if the session had no player or the player has no game, otherwise the player with
     * their game and whether they were removed from it (a running game keeps the player)
     */
    public Optional<RemovedPair> removePlayerBySession(String sessionId) {
        return dropSession(sessionId)
            .flatMap(p -> removePlayerFromGame(p.getPlayerId())
                .map(g -> new RemovedPair(p, g, true))
                .or(() -> getGame(p.getPlayerId()).map(g -> new RemovedPair(p, g, false)))
            );
    }

    /**
     * remove player from game
     *
     * @param playerId id of the player to remove
     * @return <i>empty</i> if game remains empty, <i>Game</i> if it has more players left
     */
    private Optional<Game> removePlayerFromGame(String playerId) {
        var gameRef = new AtomicReference<Game>();
        playerToGame.computeIfPresent(
            playerId, (id, game) -> {
                try {
                    game.removePlayer(id);
                    gameRef.set(game);
                    log.info("Player {} removed from the game {}", id, game);
                    return null;
                } catch (NotSupportedOperation _) {
                    return game;
                }
            }
        );
        return Optional.ofNullable(gameRef.get());
    }

    public void removePlayerById(String playerId) {
        Optional.ofNullable(playerToSession.remove(playerId))
            .map(future -> future.getNow(null))
            .ifPresent(session -> {
                sessionToPlayer.remove(session.getId());
                try {
                    session.close();
                } catch (IOException e) {
                    log.debug("error during closing session", e);
                }
            });
        playerLocks.remove(playerId);
        removePlayerFromGame(playerId);
    }

    public void clear() {
        playerToSession.clear();
        playerToGame.clear();
        sessionToPlayer.clear();
        playerLocks.clear();
    }

    public record PlayerConcurrentSources(Lock lock, Queue<Runnable> queue) {
        public static PlayerConcurrentSources create() {
            return new PlayerConcurrentSources(new ReentrantLock(), new ConcurrentLinkedQueue<>());
        }

        @Override
        public String toString() {
            return queue.stream().map(Object::toString).collect(Collectors.joining("\n"));
        }
    }

    private void suppressException(ThrowingRunnable runnable, Consumer<Exception> handler) {
        try {
            runnable.run();
        } catch (Exception ex) {
            handler.accept(ex);
        }
    }

    interface ThrowingRunnable {
        void run() throws Exception;
    }

    public record RemovedPair(GamePlayer player, Game game, boolean removed) {
    }
}
