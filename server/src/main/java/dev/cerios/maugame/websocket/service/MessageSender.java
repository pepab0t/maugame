package dev.cerios.maugame.websocket.service;

import dev.cerios.maugame.websocket.exception.MauTimeoutException;
import dev.cerios.maugame.websocket.message.Message;
import dev.cerios.maugame.websocket.store.PlayerStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.concurrent.ExecutorService;

import static dev.cerios.maugame.mauengine.locking.LockUtils.wrapLock;

@Service
@Slf4j
public class MessageSender {

    private final ExecutorService executor;
    private final PlayerStore storage;
    private final JsonMapper jsonMapper;

    public MessageSender(
        ExecutorService executor,
        PlayerStore storage,
        JsonMapper jsonMapper
    ) {
        this.executor = executor;
        this.storage = storage;
        this.jsonMapper = jsonMapper;
    }

    public void enqueue(String playerId, Message message) {
        enqueueInternal(playerId, () -> enqueueMessage(playerId, message));
    }

    /**
     * Send the message and then drop the player's session and storage, e.g. after disqualification or game destroy.
     */
    public void enqueueAndRemove(String playerId, Message message) {
        enqueueInternal(
            playerId, () -> {
                enqueueMessage(playerId, message);
                storage.removePlayerById(playerId);
            }
        );
    }

    private void enqueueInternal(String playerId, Runnable runnable) {
        var ps = storage.getPlayerSources(playerId);
        if (ps == null)
            return;
        var q = ps.queue();
        q.add(runnable);
        executor.execute(wrapLock(ps.lock(), () -> q.remove().run()));
    }

    private void enqueueMessage(String playerId, Message message) {
        try {
            var session = storage.getSession(playerId);

            sendMessage(
                session,
                new TextMessage(jsonMapper.writeValueAsString(message))
            );

            log.debug("send to {} message: {}", playerId, message);
        } catch (JacksonException e) {
            log.info("error during serialization", e);
        } catch (MauTimeoutException ignore) {
        }
    }

    private void sendMessage(WebSocketSession session, TextMessage message) {
        try {
            session.sendMessage(message);
        } catch (IOException | IllegalStateException exception) {
            log.debug("error sending message {}", message.getPayload(), exception);
        }
    }
}
