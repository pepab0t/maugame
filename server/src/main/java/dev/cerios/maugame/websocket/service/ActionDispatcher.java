package dev.cerios.maugame.websocket.service;

import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.game.action.*;
import dev.cerios.maugame.websocket.dto.action.ActionDto;
import dev.cerios.maugame.websocket.mapper.ActionMapper;
import dev.cerios.maugame.websocket.message.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ActionDispatcher implements ActionListener {

    private final MessageSender messageSender;
    private final ActionMapper actionMapper;

    @Override
    public void accept(Action action, List<String> recipientIds) {
        switch (action) {
            case RegisterAction register -> handle(register, recipientIds);
            case PlayCardAction playCard -> sendToAll(actionMapper.toDto(playCard), recipientIds);
            case DrawAction draw -> handle(draw, recipientIds);
            case PassAction pass -> sendToAll(actionMapper.toDto(pass), recipientIds);
            case PlayerShiftAction playerShift -> sendToAll(actionMapper.toDto(playerShift), recipientIds);
            case StartAction start -> sendToAll(actionMapper.toDto(start), recipientIds);
            case EndAction end -> sendToAll(actionMapper.toDto(end), recipientIds);
            case SendRankAction sendRank -> sendToAll(actionMapper.toDto(sendRank), recipientIds);
            case PlayersAction players -> sendToAll(actionMapper.toDto(players), recipientIds);
            case StartPileAction startPile -> sendToAll(actionMapper.toDto(startPile), recipientIds);
            case RemovePlayerAction removePlayer -> handle(removePlayer, recipientIds);
            case DisqualifiedAction disqualified -> handle(disqualified);
            case ReadyAction ready -> sendToAll(actionMapper.toDto(ready), recipientIds);
            case UnreadyAction unready -> sendToAll(actionMapper.toDto(unready), recipientIds);
            case DestroyAction destroy -> handle(destroy, recipientIds);
        }
    }

    private void handle(RegisterAction register, List<String> recipientIds) {
        var myRegistration = Message.createActionMessage(actionMapper.toDto(register, true));
        var otherRegistration = Message.createActionMessage(actionMapper.toDto(register, false));

        for (var recipient : recipientIds) {
            if (register.player().getPlayerId().equals(recipient)) {
                messageSender.enqueue(recipient, myRegistration);
            } else {
                messageSender.enqueue(recipient, otherRegistration);
            }
        }
    }

    public void dispatchLeader(GamePlayer leader, List<String> recipientIds) {
        sendToAll(actionMapper.toLeaderDto(leader), recipientIds);
    }

    private void sendToAll(ActionDto dto, List<String> recipientIds) {
        var message = Message.createActionMessage(dto);
        recipientIds.forEach(playerId -> messageSender.enqueue(playerId, message));
    }

    private void handle(DrawAction draw, List<String> recipientIds) {
        var visible = Message.createActionMessage(actionMapper.toVisibleDraw(draw));
        var hidden = Message.createActionMessage(actionMapper.toHiddenDraw(draw));
        recipientIds.forEach(recipient ->
            messageSender.enqueue(recipient, draw.player().getPlayerId().equals(recipient) ? visible : hidden));
    }

    private void handle(RemovePlayerAction removePlayer, List<String> recipientIds) {
        var dto = Message.createActionMessage(actionMapper.toDto(removePlayer));
        for (String recipient : recipientIds) {
            if (!recipient.equals(removePlayer.player().getPlayerId())) {
                messageSender.enqueue(recipient, dto);
            }
        }
    }

    private void handle(DisqualifiedAction disqualified) {
        messageSender.enqueueAndRemove(
            disqualified.getPlayer().getPlayerId(),
            Message.createActionMessage(actionMapper.toDto(disqualified))
        );
    }

    private void handle(DestroyAction destroy, List<String> recipientIds) {
        var message = Message.createActionMessage(actionMapper.toDto(destroy));
        recipientIds.forEach(recipient -> messageSender.enqueueAndRemove(recipient, message));
    }
}
