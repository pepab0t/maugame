package dev.cerios.maugame.mauengine.player;

import dev.cerios.maugame.mauengine.exception.GameException;
import dev.cerios.maugame.mauengine.exception.MauEngineBaseException;
import dev.cerios.maugame.mauengine.exception.NotSupportedOperation;
import dev.cerios.maugame.mauengine.game.action.*;
import lombok.Getter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.*;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;

import static dev.cerios.maugame.mauengine.TestUtils.getField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PlayerRunningStateTest {

    @Mock
    private Consumer<Collection<Player>> stateSwitcher;

    @Mock
    private ActionPublisher actionPublisher;

    @Mock
    private ScheduledExecutorService mockExecutor;

    @Mock
    private ScheduledFuture<?> mockFuture;

    private PlayerRunningState playerRunningState;
    private UUID gameId;
    private Random random;
    private ReadWriteLock globalLock;
    private List<Player> testPlayers;
    private Map<String, Integer> scores = new HashMap<>();
    private final long turnTimeoutMs = 5000L;

    @BeforeEach
    void setUp() {
        gameId = UUID.randomUUID();
        random = new Random(42); // Fixed seed for predictable tests
        globalLock = new ReentrantReadWriteLock();

        // Create test players
        testPlayers = List.of(
            new Player("player1", "user1", gameId),
            new Player("player2", "user2", gameId),
            new Player("player3", "user3", gameId)
        );

        scores = new HashMap<>();
    }

    @AfterEach
    void tearDown() {
        if (playerRunningState != null) {
            // Clean up any running executors
            try {
                var executor = playerRunningState.getClass().getDeclaredField("executor");
                executor.setAccessible(true);
                ScheduledExecutorService executorService = (ScheduledExecutorService) executor.get(playerRunningState);
                if (executorService != null && !executorService.isShutdown()) {
                    executorService.shutdownNow();
                }
            } catch (Exception e) {
                // Ignore cleanup errors
            }
        }
    }

    private PlayerRunningState createPlayerRunningStateWithMockExecutor() {
        doReturn(mockFuture).when(mockExecutor).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
        return new PlayerRunningState(
            gameId,
            random,
            testPlayers,
            scores,
            turnTimeoutMs,
            stateSwitcher,
            globalLock,
            actionPublisher,
            mockExecutor,
            _ -> {},
            1000
        );
    }

    @Test
    void constructor_ShouldInitializeCorrectly() {
        // When
        playerRunningState = new PlayerRunningState(
            gameId,
            random,
            testPlayers,
            scores,
            turnTimeoutMs,
            stateSwitcher,
            globalLock,
            actionPublisher,
            _ -> {},
            1000
        );
        playerRunningState.initializePlayer();

        // Then
        assertNotNull(playerRunningState);
        assertEquals(3, playerRunningState.getPlayers().size());
        assertNotNull(playerRunningState.getCurrentPlayer());
        assertThat(playerRunningState.getPlayers()).allSatisfy(p -> assertEquals(gameId, p.getGameId()));
        assertTrue(playerRunningState.getPlayerRank().isEmpty());

        verify(actionPublisher).publish(any(PlayerShiftAction.class));
    }

    @Test
    void getPlayers_ShouldReturnUnmodifiableCollection() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When
        Collection<Player> players = playerRunningState.getPlayers();

        // Then
        assertEquals(3, players.size());
        assertThrows(
            UnsupportedOperationException.class,
            () -> players.add(new Player("newId", "newUser", gameId))
        );
    }

    @Test
    void getCurrentPlayer_ShouldReturnValidPlayer() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();

        // When
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        // Then
        assertNotNull(currentPlayer);
        assertTrue(testPlayers.contains(currentPlayer));
    }

    @Test
    void registerPlayer_ShouldThrowNotSupportedOperation() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When & Then
        assertThrows(
            NotSupportedOperation.class,
            () -> playerRunningState.registerPlayer("newUser")
        );
    }

    @Test
    void removePlayer_ShouldThrowNotSupportedOperation() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When & Then
        assertThrows(
            NotSupportedOperation.class,
            () -> playerRunningState.removePlayer("player1")
        );
    }

    @Test
    void getPlayer_ShouldReturnExistingPlayer() throws GameException {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When
        Player player = playerRunningState.getPlayer("player1");

        // Then
        assertNotNull(player);
        assertEquals("player1", player.getPlayerId());
        assertEquals("user1", player.getUsername());
    }

    @Test
    void getPlayer_ShouldThrowExceptionForNonExistentPlayer() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When & Then
        GameException exception = assertThrows(
            GameException.class,
            () -> playerRunningState.getPlayer("nonExistentPlayer")
        );

        assertEquals("No player with id `nonExistentPlayer` was found.", exception.getMessage());
    }

    @Test
    void getPlayerForPlay_ShouldWorkForCurrentPlayer() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        PlayerRunningState.FunctionChecked<Player, Boolean> playerFunction =
            player -> {
                assertEquals(currentPlayer, player);
                return false; // Don't win
            };

        // When & Then
        assertDoesNotThrow(() ->
            playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), playerFunction));

        // Verify poke was called (future should be cancelled)
        verify(mockFuture).cancel(true);
        // Verify next player shift
        verify(actionPublisher, atLeast(2)).publish(any(PlayerShiftAction.class));
    }

    @Test
    void getPlayerForPlay_ShouldThrowExceptionForWrongPlayer() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        // Find a non-current player
        Player nonCurrentPlayer = testPlayers.stream()
            .filter(p -> !p.getPlayerId().equals(currentPlayer.getPlayerId()))
            .findFirst()
            .get();
        String nonCurrentPlayerId = nonCurrentPlayer.getPlayerId();

        PlayerRunningState.FunctionChecked<Player, Boolean> playerFunction =
            player -> false;

        // When & Then
        GameException exception = assertThrows(
            GameException.class,
            () -> playerRunningState.getPlayerForPlay(nonCurrentPlayerId, playerFunction)
        );

        assertEquals("It's not a %s's turn.".formatted(nonCurrentPlayer.getUsername()), exception.getMessage());
    }

    @Test
    void getPlayerForPlay_ShouldHandleWinCondition() throws MauEngineBaseException {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        PlayerRunningState.FunctionChecked<Player, Boolean> winFunction =
            _ -> true; // Player wins

        // When
        playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), winFunction);
        playerRunningState.approveWinCandidates();

        // Then
        assertTrue(currentPlayer.isFinished());
        assertEquals(1, playerRunningState.getPlayerRank().size());
        assertEquals(currentPlayer.getUsername(), playerRunningState.getPlayerRank().get(0));
        verify(actionPublisher).publish(any(SendRankAction.class));
    }

    @Test
    void getPlayerForPlay_shouldAddCandidateWhenOnlyOnePlayerLeft() throws Exception {
        // Given
        List<Player> twoPlayers = List.of(
            new Player("player1", "user1", gameId),
            new Player("player2", "user2", gameId)
        );

        var switcher = new Consumer<Collection<Player>>() {
            @Getter
            private final Collection<Player> players = new LinkedList<>();

            @Override
            public void accept(Collection<Player> players) {
                this.players.addAll(players);
            }
        };

        playerRunningState = new PlayerRunningState(
            gameId,
            random,
            twoPlayers,
            scores,
            turnTimeoutMs,
            switcher,
            globalLock,
            actionPublisher,
            mockExecutor,
            _ -> {},
            1000
        );
        doReturn(mockFuture).when(mockExecutor).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));

        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();
        PlayerRunningState.FunctionChecked<Player, Boolean> winFunction = _ -> true; // Player wins

        // When
        playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), winFunction);

        // Then
        verify(actionPublisher, never()).publish(any(EndAction.class));
        assertThat(switcher.getPlayers()).isEmpty();
        assertThat(playerRunningState.getPlayerRank()).isEmpty(); // Both players should be in rank
        assertThat((Queue<Player>) getField(playerRunningState, "winCandidates")).hasSize(1);
    }

    @Test
    void listenDisqualify_ShouldAddListener() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        Consumer<Player> listener = mock(Consumer.class);

        // When
        assertDoesNotThrow(() -> playerRunningState.listenDisqualify(listener));

        // Then
        // Verify by triggering a timeout scenario
        try {
            var listenersField = PlayerRunningState.class.getDeclaredField("disqualifyListeners");
            listenersField.setAccessible(true);
            List<Consumer<Player>> listeners = (List<Consumer<Player>>) listenersField.get(playerRunningState);
            assertEquals(1, listeners.size());
        } catch (Exception e) {
            fail("Failed to verify listeners: " + e.getMessage());
        }
    }

    @Test
    void getLastExpire_ShouldReturnExpireTime() throws MauEngineBaseException {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        // Simulate a turn
        PlayerRunningState.FunctionChecked<Player, Boolean> playerFunction =
            player -> false;
        playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), playerFunction);

        Player nextCurrentPlayer = playerRunningState.getCurrentPlayer();

        // When
        long expireTime = playerRunningState.getLastExpire(nextCurrentPlayer.getPlayerId());

        // Then
        assertTrue(expireTime > 0); // Should have a valid expire time
    }

    @Test
    void getLastExpire_ShouldReturnMinusOneForNonExistentFuture() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();

        // When
        long expireTime = playerRunningState.getLastExpire("nonExistentPlayer");

        // Then
        assertEquals(-1L, expireTime);
    }

    @Test
    void getPlayerRank_ShouldReturnUnmodifiableList() throws MauEngineBaseException {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        // Make a player win
        PlayerRunningState.FunctionChecked<Player, Boolean> winFunction =
            player -> true;
        playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), winFunction);
        playerRunningState.approveWinCandidates();

        // When
        List<String> rank = playerRunningState.getPlayerRank();

        // Then
        assertEquals(1, rank.size());
        assertEquals(currentPlayer.getUsername(), rank.get(0));
        assertThrows(
            UnsupportedOperationException.class,
            () -> rank.add("newPlayer")
        );
    }

    @Test
    void futureWithTimeout_ShouldCancelCorrectly() {
        // Given
        Future<?> mockInnerFuture = mock(Future.class);
        long expireTime = System.currentTimeMillis() + 1000;

        PlayerRunningState.FutureWithTimeout futureWithTimeout =
            new PlayerRunningState.FutureWithTimeout(mockInnerFuture, expireTime);

        // When
        futureWithTimeout.cancel();

        // Then
        verify(mockInnerFuture).cancel(true);
        assertEquals(expireTime, futureWithTimeout.expireAtMs());
    }

    @Test
    void timeoutScenario_ShouldDisqualifyPlayerAfterRepeatedTimeouts() throws Exception {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        Consumer<Player> disqualifyListener = mock(Consumer.class);
        playerRunningState.listenDisqualify(disqualifyListener);

        // every player has already timed out 3 times, so the next turn timeout disqualifies
        var wrappers = (Map<String, PlayerRunningState.PlayerWrapper>) getField(playerRunningState, "players");
        for (var wrapper : wrappers.values()) {
            for (int i = 0; i < 3; i++) wrapper.increaseTimeoutCount();
        }
        playerRunningState.initializePlayer();
        var currentPlayer = playerRunningState.getCurrentPlayer();

        // Capture the timeout runnable
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(mockExecutor, atLeastOnce()).schedule(
            runnableCaptor.capture(), eq(turnTimeoutMs), eq(TimeUnit.MILLISECONDS));

        Runnable timeoutRunnable = runnableCaptor.getValue();

        // When
        timeoutRunnable.run();

        // Then
        ArgumentCaptor<DisqualifiedAction> disqualifiedCaptor = ArgumentCaptor.forClass(DisqualifiedAction.class);
        var inOrder = inOrder(actionPublisher, disqualifyListener);
        inOrder.verify(actionPublisher).publish(disqualifiedCaptor.capture());
        inOrder.verify(actionPublisher).publish(new RemovePlayerAction(currentPlayer));
        inOrder.verify(disqualifyListener).accept(currentPlayer);
        assertEquals(currentPlayer, disqualifiedCaptor.getValue().getPlayer());
        assertThat(playerRunningState.getPlayers()).doesNotContain(currentPlayer);
    }

    @Test
    void multiplePlayersWinning_ShouldMaintainCorrectRanking() throws MauEngineBaseException {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();

        Player firstPlayer = playerRunningState.getCurrentPlayer();
        String firstName = firstPlayer.getUsername();

        // First player wins
        PlayerRunningState.FunctionChecked<Player, Boolean> winFunction =
            player -> true;
        playerRunningState.getPlayerForPlay(firstPlayer.getPlayerId(), winFunction);

        // Second player wins
        Player secondPlayer = playerRunningState.getCurrentPlayer();
        String secondName = secondPlayer.getUsername();
        playerRunningState.getPlayerForPlay(secondPlayer.getPlayerId(), winFunction);
        playerRunningState.approveWinCandidates();

        // Then
        List<String> rank = playerRunningState.getPlayerRank();
        assertEquals(3, rank.size()); // All players should be in final rank
        assertEquals(firstName, rank.get(0));
        assertEquals(secondName, rank.get(1));

        verify(stateSwitcher).accept(anyCollection()); // Game should end
    }

    @Test
    void biFunctionChecked_ShouldHandleExceptions() {
        // Given
        playerRunningState = createPlayerRunningStateWithMockExecutor();
        playerRunningState.initializePlayer();
        Player currentPlayer = playerRunningState.getCurrentPlayer();

        PlayerRunningState.FunctionChecked<Player, Boolean> throwingFunction =
            player -> {
                throw new GameException("Test exception");
            };

        // When & Then
        assertThrows(
            GameException.class,
            () -> playerRunningState.getPlayerForPlay(currentPlayer.getPlayerId(), throwingFunction)
        );
    }
}