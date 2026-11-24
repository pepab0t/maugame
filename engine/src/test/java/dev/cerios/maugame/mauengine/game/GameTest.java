package dev.cerios.maugame.mauengine.game;

import dev.cerios.maugame.mauengine.TestUtils.ActionCollector;
import dev.cerios.maugame.mauengine.exception.MauEngineBaseException;
import dev.cerios.maugame.mauengine.game.action.*;
import dev.cerios.maugame.mauengine.player.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static dev.cerios.maugame.mauengine.TestUtils.createCollector;
import static org.assertj.core.api.Assertions.assertThat;

class GameTest {

    private static final GameSettings SETTINGS = new GameSettings() {
        public int getMinPlayers() {
            return 2;
        }

        public int getMaxPlayers() {
            return 5;
        }

        public long getTurnTimeoutMs() {
            return 60_000;
        }

        public long getNpcIntervalMs() {
            return 1_000;
        }
    };

    private ActionCollector collector;
    private Game game;

    @BeforeEach
    void setUp() {
        collector = createCollector();
        game = new GameFactory(new Random(42)).createGame(SETTINGS, collector.getListener());
    }

    private void startGame() throws MauEngineBaseException {
        var player1 = game.registerPlayer("user1");
        var player2 = game.registerPlayer("user2");
        collector.clear();
        game.setReady(player1.getPlayerId());
        game.setReady(player2.getPlayerId());
    }

    @Test
    void start_ShouldPublishGlobalStartActions() throws MauEngineBaseException {
        // When
        startGame();

        // Then
        assertThat(collector.getActions()).extracting(Action::getType).containsExactly(
            Action.ActionType.READY,
            Action.ActionType.READY,
            Action.ActionType.START_GAME,
            Action.ActionType.START_PILE,
            Action.ActionType.DRAW,
            Action.ActionType.DRAW,
            Action.ActionType.PLAYER_SHIFT
        );
        var draws = collector.getActions(DrawAction.class);
        assertThat(draws).extracting(DrawAction::player).containsExactlyInAnyOrderElementsOf(game.getAllPlayers());
        assertThat(game.getAllPlayers()).extracting(GamePlayer::getGameId).containsOnly(game.getId());
        assertThat(draws).allSatisfy(draw -> assertThat(draw.cardsDrawn()).hasSize(4));
    }

    @Test
    void start_DrawActionShouldNotReflectLaterHandChanges() throws MauEngineBaseException {
        // Given
        startGame();
        var currentPlayer = collector.getActions(PlayerShiftAction.class).getLast().getPlayer();
        var initialDraw = collector.getActions(DrawAction.class).stream()
            .filter(draw -> draw.player().equals(currentPlayer))
            .findFirst()
            .orElseThrow();

        // When
        game.playPassMove(currentPlayer.getPlayerId());

        // Then
        assertThat(currentPlayer.getHand()).hasSize(5);
        assertThat(initialDraw.cardsDrawn()).hasSize(4);
    }

    @Test
    void getCurrentState_ShouldReturnRunningSnapshotWithoutPublishing() throws MauEngineBaseException {
        // Given
        startGame();
        collector.clear();

        // When
        List<Action> state = game.getCurrentState();

        // Then
        assertThat(state).extracting(Action::getType).containsExactly(
            Action.ActionType.PLAYERS,
            Action.ActionType.START_GAME,
            Action.ActionType.START_PILE,
            Action.ActionType.DRAW,
            Action.ActionType.DRAW,
            Action.ActionType.PLAYER_SHIFT,
            Action.ActionType.PLAYER_RANK
        );
        assertThat(collector.getActions()).isEmpty();
    }

    @Test
    void getCurrentState_ShouldReturnLobbySnapshotWithoutPublishing() throws MauEngineBaseException {
        // Given
        var player1 = game.registerPlayer("user1");
        game.registerPlayer("user2");
        game.setReady(player1.getPlayerId());
        collector.clear();

        // When
        List<Action> state = game.getCurrentState();

        // Then
        assertThat(state).containsExactly(
            new PlayersAction(game.getAllPlayers().stream().map(Player.class::cast).toList()),
            new LeaderAction("user1"),
            new ReadyAction("user1")
        );
        assertThat(collector.getActions()).isEmpty();
    }
}
