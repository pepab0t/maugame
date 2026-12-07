package dev.cerios.maugame.websocket.service;

import dev.cerios.maugame.mauengine.card.Card;
import dev.cerios.maugame.mauengine.card.CardType;
import dev.cerios.maugame.mauengine.card.Color;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.game.action.*;
import dev.cerios.maugame.mauengine.player.Player;
import dev.cerios.maugame.websocket.dto.action.*;
import dev.cerios.maugame.websocket.mapper.ActionMapper;
import dev.cerios.maugame.websocket.message.ActionMessage;
import dev.cerios.maugame.websocket.message.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActionDispatcherTest {

    @Mock
    private MessageSender messageSender;

    @Mock
    private ActionMapper actionMapper;

    @InjectMocks
    private ActionDispatcher dispatcher;

    @Test
    void register_ShouldSendPrivateDtoToJoinerAndPublicDtoToOthersOnce() {
        // Given
        var register = new RegisterAction(UUID.randomUUID(), player("joiner"));
        var mine = mock(RegisterActionDto.class);
        var others = mock(RegisterActionDto.class);
        when(actionMapper.toDto(register, true)).thenReturn(mine);
        when(actionMapper.toDto(register, false)).thenReturn(others);

        // When
        dispatcher.accept(register, List.of("joiner", "other"));

        // Then
        assertThat(sentActions()).containsExactly(
            Map.entry("joiner", List.of(mine)),
            Map.entry("other", List.of(others))
        );
    }

    @Test
    void draw_ShouldSendCardsToOwnerAndCountToOthers() {
        // Given
        var draw = new DrawAction(player("owner"), List.of(new Card(CardType.SEVEN, Color.HEARTS)));
        var visible = mock(DrawActionDto.class);
        var hidden = mock(HiddenDrawDto.class);
        when(actionMapper.toVisibleDraw(draw)).thenReturn(visible);
        when(actionMapper.toHiddenDraw(draw)).thenReturn(hidden);

        // When
        dispatcher.accept(draw, List.of("owner", "other"));

        // Then
        assertThat(sentActions()).containsExactly(
            Map.entry("owner", List.of(visible)),
            Map.entry("other", List.of(hidden))
        );
    }

    @Test
    void removePlayer_ShouldNotBeSentToRemovedPlayer() {
        // Given
        var removed = mock(Player.class);
        when(removed.getPlayerId()).thenReturn("removed");
        var remove = new RemovePlayerAction(removed, 0);
        var dto = mock(RemovePlayerActionDto.class);
        when(actionMapper.toDto(remove)).thenReturn(dto);

        // When
        dispatcher.accept(remove, List.of("removed", "a", "b"));

        // Then
        assertThat(sentActions()).containsExactly(
            Map.entry("a", List.of(dto)),
            Map.entry("b", List.of(dto))
        );
    }

    @Test
    void disqualified_ShouldBeSentToDisqualifiedPlayerAndRemoveThem() {
        // Given
        var disqualified = new DisqualifiedAction(player("kicked"));
        var dto = mock(DisqualifiedActionDto.class);
        when(actionMapper.toDto(disqualified)).thenReturn(dto);

        // When
        dispatcher.accept(disqualified, List.of("kicked"));

        // Then
        var message = ArgumentCaptor.forClass(Message.class);
        verify(messageSender).enqueueAndRemove(eq("kicked"), message.capture());
        assertThat(((ActionMessage) message.getValue()).getAction()).isSameAs(dto);
        verify(messageSender, never()).enqueue(anyString(), any());
    }

    @Test
    void destroy_ShouldBeSentToEveryRecipientAndRemoveThem() {
        // Given
        var destroy = new DestroyAction(UUID.randomUUID());
        var dto = mock(DestroyActionDto.class);
        when(actionMapper.toDto(destroy)).thenReturn(dto);

        // When
        dispatcher.accept(destroy, List.of("a", "b"));

        // Then
        var message = ArgumentCaptor.forClass(Message.class);
        verify(messageSender).enqueueAndRemove(eq("a"), message.capture());
        verify(messageSender).enqueueAndRemove(eq("b"), message.capture());
        assertThat(message.getAllValues())
            .extracting(m -> ((ActionMessage) m).getAction())
            .containsOnly(dto);
        verify(messageSender, never()).enqueue(anyString(), any());
    }

    @Test
    void broadcast_ShouldSendSameDtoOncePerRecipient() {
        // Given
        var ready = new ReadyAction("user1");
        var dto = mock(ReadyActionDto.class);
        when(actionMapper.toDto(ready)).thenReturn(dto);

        // When
        dispatcher.accept(ready, List.of("a", "b"));

        // Then
        assertThat(sentActions()).containsExactly(
            Map.entry("a", List.of(dto)),
            Map.entry("b", List.of(dto))
        );
    }

    @Test
    void broadcast_ShouldSendNothingWithoutRecipients() {
        // When
        dispatcher.accept(new ReadyAction("user1"), List.of());

        // Then
        verifyNoInteractions(messageSender);
    }

    @Test
    void dispatchLeader_ShouldSendLeaderDtoOncePerRecipient() {
        // Given
        var leader = mock(GamePlayer.class);
        var dto = mock(LeaderActionDto.class);
        when(actionMapper.toLeaderDto(leader)).thenReturn(dto);

        // When
        dispatcher.dispatchLeader(leader, List.of("a", "b"));

        // Then
        assertThat(sentActions()).containsExactly(
            Map.entry("a", List.of(dto)),
            Map.entry("b", List.of(dto))
        );
    }

    private GamePlayer player(String playerId) {
        var player = mock(GamePlayer.class);
        when(player.getPlayerId()).thenReturn(playerId);
        return player;
    }

    /**
     * @return DTOs passed to {@link MessageSender#enqueue(String, Message)}, grouped by recipient in send order
     */
    private Map<String, List<ActionDto>> sentActions() {
        var recipients = ArgumentCaptor.forClass(String.class);
        var messages = ArgumentCaptor.forClass(Message.class);
        verify(messageSender, atLeast(0)).enqueue(recipients.capture(), messages.capture());

        var sent = new LinkedHashMap<String, List<ActionDto>>();
        for (int i = 0; i < recipients.getAllValues().size(); i++) {
            var dto = ((ActionMessage) messages.getAllValues().get(i)).getAction();
            sent.computeIfAbsent(recipients.getAllValues().get(i), _ -> new java.util.ArrayList<>()).add(dto);
        }
        return sent;
    }
}
