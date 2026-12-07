package dev.cerios.maugame.websocket.service;

import dev.cerios.maugame.websocket.message.ServerMessage;
import dev.cerios.maugame.websocket.store.PlayerStore;
import dev.cerios.maugame.websocket.store.PlayerStore.PlayerConcurrentSources;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageSenderTest {

    private static final String PLAYER_ID = "p1";

    @Mock
    private PlayerStore storage;

    @Mock
    private WebSocketSession session;

    private ExecutorService executor;
    private MessageSender sender;

    @BeforeEach
    void setUp() {
        executor = Executors.newSingleThreadExecutor();
        sender = new MessageSender(executor, storage, JsonMapper.builder().build());
        when(storage.getPlayerSources(PLAYER_ID)).thenReturn(PlayerConcurrentSources.create());
        when(storage.getSession(PLAYER_ID)).thenReturn(session);
    }

    @Test
    void enqueueAndRemove_ShouldRemovePlayerAfterMessageIsSent() throws Exception {
        // When
        sender.enqueueAndRemove(PLAYER_ID, ServerMessage.ofInfo("bye"));
        awaitQueue();

        // Then
        var inOrder = inOrder(session, storage);
        inOrder.verify(session).sendMessage(any(TextMessage.class));
        inOrder.verify(storage).removePlayerById(PLAYER_ID);
    }

    @Test
    void enqueueAndRemove_ShouldSendEarlierMessagesBeforeRemoval() throws Exception {
        // When
        sender.enqueue(PLAYER_ID, ServerMessage.ofInfo("first"));
        sender.enqueueAndRemove(PLAYER_ID, ServerMessage.ofInfo("last"));
        awaitQueue();

        // Then
        var sent = ArgumentCaptor.forClass(TextMessage.class);
        var inOrder = inOrder(session, storage);
        inOrder.verify(session, times(2)).sendMessage(sent.capture());
        inOrder.verify(storage).removePlayerById(PLAYER_ID);
        assertThat(sent.getAllValues()).extracting(TextMessage::getPayload).satisfiesExactly(
            first -> assertThat(first).contains("first"),
            last -> assertThat(last).contains("last")
        );
    }

    @Test
    void enqueueAndRemove_ShouldRemovePlayerEvenWhenSendingFails() throws Exception {
        // Given
        doThrow(new IOException("closed")).when(session).sendMessage(any());

        // When
        sender.enqueueAndRemove(PLAYER_ID, ServerMessage.ofInfo("bye"));
        awaitQueue();

        // Then
        verify(storage).removePlayerById(PLAYER_ID);
    }

    private void awaitQueue() throws InterruptedException {
        executor.shutdown();
        assertThat(executor.awaitTermination(1, TimeUnit.SECONDS)).isTrue();
    }
}
