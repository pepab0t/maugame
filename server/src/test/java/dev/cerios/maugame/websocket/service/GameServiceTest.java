package dev.cerios.maugame.websocket.service;

import dev.cerios.maugame.mauengine.game.Game;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.player.NpcPlayer;
import dev.cerios.maugame.websocket.event.DisconnectEvent;
import dev.cerios.maugame.websocket.event.ReconnectEvent;
import dev.cerios.maugame.websocket.message.Message;
import dev.cerios.maugame.websocket.message.ServerMessage;
import dev.cerios.maugame.websocket.message.ServerMessage.DisconnectMessageBody;
import dev.cerios.maugame.websocket.message.ServerMessage.ReconnectMessageBody;
import dev.cerios.maugame.websocket.store.GameStorage;
import dev.cerios.maugame.websocket.store.PlayerStore;
import dev.cerios.maugame.websocket.store.PlayerStore.RemovedPair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    private static final String SESSION_ID = "s1";

    @Mock
    private PlayerStore storage;

    @Mock
    private MessageSender distributor;

    @Mock
    private GameStorage gameStorage;

    @Mock
    private ApplicationEventPublisher publisher;

    @InjectMocks
    private GameService gameService;

    @Mock
    private Game game;

    @Mock
    private GamePlayer player;

    @Mock
    private GamePlayer other;

    @Mock
    private NpcPlayer npc;

    @BeforeEach
    void setUp() {
        lenient().when(player.getPlayerId()).thenReturn("p1");
        lenient().when(player.getUsername()).thenReturn("user1");
        lenient().when(other.getPlayerId()).thenReturn("p2");
    }

    @Test
    void disconnectPlayer_ShouldRemoveEmptyGame() {
        // Given
        var gameId = UUID.randomUUID();
        when(storage.removePlayerBySession(SESSION_ID)).thenReturn(Optional.of(new RemovedPair(player, game, true)));
        when(game.getPlayerCount()).thenReturn(0);
        when(game.getId()).thenReturn(gameId);

        // When
        gameService.disconnectPlayer(new DisconnectEvent(SESSION_ID));

        // Then
        verify(gameStorage).remove(gameId);
        verifyNoInteractions(distributor);
    }

    @Test
    void disconnectPlayer_ShouldNotifyOtherHumanPlayersWhenPlayerWasRemoved() {
        // Given
        when(storage.removePlayerBySession(SESSION_ID)).thenReturn(Optional.of(new RemovedPair(player, game, true)));
        when(game.getPlayerCount()).thenReturn(2);
        doReturn(List.of(other, npc)).when(game).getAllPlayers();

        // When
        gameService.disconnectPlayer(new DisconnectEvent(SESSION_ID));

        // Then
        assertThat(sentBody("p2")).isInstanceOf(DisconnectMessageBody.class).extracting("username").isEqualTo("user1");
        verify(gameStorage, never()).remove(any());
    }

    @Test
    void disconnectPlayer_ShouldNotifyOtherHumanPlayersWhenRunningGameKeepsPlayer() {
        // Given
        when(storage.removePlayerBySession(SESSION_ID)).thenReturn(Optional.of(new RemovedPair(player, game, false)));
        doReturn(List.of(player, other, npc)).when(game).getAllPlayers();

        // When
        gameService.disconnectPlayer(new DisconnectEvent(SESSION_ID));

        // Then
        assertThat(sentBody("p2")).isInstanceOf(DisconnectMessageBody.class).extracting("username").isEqualTo("user1");
        verify(gameStorage, never()).remove(any());
    }

    @Test
    void reconnected_ShouldNotifyOtherHumanPlayers() {
        // Given
        when(storage.getGame("p1")).thenReturn(Optional.of(game));
        doReturn(List.of(player, other, npc)).when(game).getAllPlayers();

        // When
        gameService.reconnected(new ReconnectEvent(player));

        // Then
        assertThat(sentBody("p2")).isInstanceOf(ReconnectMessageBody.class).extracting("username").isEqualTo("user1");
    }

    @Test
    void reconnectPlayer_ShouldOnlyValidateThePlayer() throws Exception {
        // Given
        when(storage.getGame("p1")).thenReturn(Optional.of(game));
        doReturn(player).when(game).getPlayer("p1");

        // When
        var result = gameService.reconnectPlayer("user1", "p1");

        // Then
        assertThat(result).isSameAs(player);
        verifyNoInteractions(distributor);
    }

    /**
     * Verifies that exactly one message was sent, to the given player, and returns its server message body.
     */
    private ServerMessage.MessageBody sentBody(String playerId) {
        var message = ArgumentCaptor.forClass(Message.class);
        verify(distributor).enqueue(eq(playerId), message.capture());
        verify(distributor).enqueue(anyString(), any(Message.class));
        return ((ServerMessage<?>) message.getValue()).getBody();
    }
}
