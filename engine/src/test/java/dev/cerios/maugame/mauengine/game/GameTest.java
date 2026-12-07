package dev.cerios.maugame.mauengine.game;

import dev.cerios.maugame.mauengine.TestUtils.ActionCollector;
import dev.cerios.maugame.mauengine.TestUtils.LeaderEvent;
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
        game = new GameFactory(new Random(42)).createGame(
            SETTINGS, collector.getListener(), collector.getLeaderListener());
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
        assertThat(collector.getActions()).extracting(Object::getClass).containsExactly(
            ReadyAction.class,
            ReadyAction.class,
            StartAction.class,
            StartPileAction.class,
            DrawAction.class,
            DrawAction.class,
            PlayerShiftAction.class
        );
        var draws = collector.getActions(DrawAction.class);
        assertThat(draws).extracting(DrawAction::player).containsExactlyInAnyOrderElementsOf(game.getAllPlayers());
        assertThat(game.getAllPlayers()).extracting(GamePlayer::getGameId).containsOnly(game.getId());
        assertThat(draws).allSatisfy(draw -> assertThat(draw.cardsDrawn()).hasSize(4));
    }

    @Test
    void start_DrawActionsShouldGoToAllPlayers() throws MauEngineBaseException {
        // When
        startGame();

        // Then
        var playerIds = game.getAllPlayers().stream().map(GamePlayer::getPlayerId).toList();
        assertThat(collector.getActions(DrawAction.class)).allSatisfy(
            draw -> assertThat(collector.getRecipients(draw)).containsExactlyInAnyOrderElementsOf(playerIds)
        );
    }

    @Test
    void registerPlayer_ShouldPublishToHumanPlayersOnly() throws MauEngineBaseException {
        // Given
        var player1 = game.registerPlayer("user1");
        var npc = game.addNpc(player1.getPlayerId());

        // When
        var player2 = game.registerPlayer("user2");

        // Then
        var registrations = collector.getActions(RegisterAction.class);
        assertThat(registrations).extracting(RegisterAction::player).containsExactly(player1, npc, player2);
        assertThat(collector.getRecipients(registrations.get(1))).containsExactly(player1.getPlayerId());
        assertThat(collector.getRecipients(registrations.get(2)))
            .containsExactlyInAnyOrder(player1.getPlayerId(), player2.getPlayerId());
        assertThat(collector.getActions()).allSatisfy(
            action -> assertThat(collector.getRecipients(action)).doesNotContain(npc.getPlayerId())
        );
    }

    @Test
    void registerPlayer_ShouldAnnounceLeaderToAllAndExistingLeaderOnlyToJoiner() throws MauEngineBaseException {
        // When
        var player1 = game.registerPlayer("user1");
        var player2 = game.registerPlayer("user2");

        // Then
        assertThat(collector.getLeaderEvents()).containsExactly(
            new LeaderEvent(player1, List.of(player1.getPlayerId())),
            new LeaderEvent(player1, List.of(player2.getPlayerId()))
        );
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
        assertThat(state).extracting(Object::getClass).containsExactly(
            PlayersAction.class,
            StartAction.class,
            StartPileAction.class,
            DrawAction.class,
            DrawAction.class,
            PlayerShiftAction.class,
            SendRankAction.class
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
            new ReadyAction("user1")
        );
        assertThat(collector.getActions()).isEmpty();
    }
}
