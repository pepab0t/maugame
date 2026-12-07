package dev.cerios.maugame.websocket.store;

import dev.cerios.maugame.mauengine.exception.NotSupportedOperation;
import dev.cerios.maugame.mauengine.game.Game;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.websocket.store.PlayerStore.RemovedPair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.WebSocketSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerStoreTest {

    private static final String PLAYER_ID = "p1";
    private static final String SESSION_ID = "s1";

    @Mock
    private GamePlayer player;

    @Mock
    private WebSocketSession session;

    @Mock
    private Game game;

    private PlayerStore store;

    @BeforeEach
    void setUp() {
        store = new PlayerStore();
        when(player.getPlayerId()).thenReturn(PLAYER_ID);
        when(session.getId()).thenReturn(SESSION_ID);
        store.registerSession(player, session);
        store.registerGame(PLAYER_ID, game);
    }

    @Test
    void removePlayerBySession_ShouldReportRemovedPlayer() {
        // When
        var result = store.removePlayerBySession(SESSION_ID);

        // Then
        assertThat(result).contains(new RemovedPair(player, game, true));
        assertThat(store.getGame(PLAYER_ID)).isEmpty();
    }

    @Test
    void removePlayerBySession_ShouldReportPlayerKeptByRunningGame() {
        // Given
        doThrow(new NotSupportedOperation("running")).when(game).removePlayer(PLAYER_ID);

        // When
        var result = store.removePlayerBySession(SESSION_ID);

        // Then
        assertThat(result).contains(new RemovedPair(player, game, false));
        assertThat(store.getGame(PLAYER_ID)).contains(game);
    }

    @Test
    void removePlayerBySession_ShouldBeEmptyForUnknownSession() {
        // When
        var result = store.removePlayerBySession("unknown");

        // Then
        assertThat(result).isEmpty();
    }
}
