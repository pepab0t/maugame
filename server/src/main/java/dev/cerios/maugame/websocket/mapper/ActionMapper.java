package dev.cerios.maugame.websocket.mapper;

import dev.cerios.maugame.mauengine.card.CardType;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.game.action.*;
import dev.cerios.maugame.websocket.dto.action.*;
import dev.cerios.maugame.websocket.dto.player.PlayerDto;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.springframework.beans.factory.annotation.Autowired;

import static org.mapstruct.MappingConstants.ComponentModel.SPRING;

@Mapper(componentModel = SPRING, imports = CardType.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public abstract class ActionMapper {
    @Autowired
    protected PlayerMapper playerMapper;

    @Mapping(target = "cards", source = "action.cardsDrawn")
    @Mapping(target = "type", constant = "DRAW")
    public abstract DrawActionDto toVisibleDraw(DrawAction action);

    @Mapping(target = "playerDto", expression = "java(playerMapper.toPublicDto(action.player()))")
    @Mapping(target = "count", expression = "java(action.cardsDrawn().size())")
    @Mapping(target = "type", constant = "HIDDEN_DRAW")
    public abstract HiddenDrawDto toHiddenDraw(DrawAction action);

    @Mapping(target = "type", constant = "END_GAME")
    public abstract EndActionDto toDto(EndAction action);

    @Mapping(target = "playerDto", expression = "java(playerMapper.toPublicDto(action.player()))")
    @Mapping(target = "type", constant = "PASS")
    public abstract PlayerActionDto toDto(PassAction action);

    @Mapping(target = "playerDto", expression = "java(playerMapper.toPublicDto(action.player()))")
    @Mapping(target = "type", constant = "PLAY_CARD")
    @Mapping(
        target = "nextColor",
        expression = "java(action.card().type() == CardType.QUEEN ? action.nextColor() : null)"
    )
    public abstract PlayCardActionDto toDto(PlayCardAction action);

    @Mapping(target = "players", expression = "java(action.players().stream().map(p -> p.getUsername()).toList())")
    @Mapping(target = "type", constant = "PLAYERS")
    public abstract ShowPlayersActionDto toDto(PlayersAction action);

    @Mapping(target = "playerDto", expression = "java(playerMapper.toPublicDto(action.getPlayer()))")
    @Mapping(target = "expireAtMs", source = "action.expireAtMs")
    @Mapping(target = "type", constant = "PLAYER_SHIFT")
    public abstract PlayerShiftActionDto toDto(PlayerShiftAction action);

    @Mapping(target = "playerDto", expression = "java(mapRegisterPlayer(action, isMe))")
    @Mapping(target = "type", constant = "REGISTER_PLAYER")
    public abstract RegisterActionDto toDto(RegisterAction action, @Context boolean isMe);

    @Mapping(target = "playerDto", expression = "java(playerMapper.toPublicDto(action.player()))")
    @Mapping(target = "type", constant = "REMOVE_PLAYER")
    public abstract RemovePlayerActionDto toDto(RemovePlayerAction action);

    @Mapping(target = "players", expression = "java(action.playerRank().stream().toList())")
    @Mapping(target = "type", constant = "PLAYER_RANK")
    public abstract ShowPlayersActionDto toDto(SendRankAction action);

    @Mapping(target = "type", constant = "START_GAME")
    public abstract GameIdActionDto toDto(StartAction action);

    @Mapping(target = "type", constant = "DISQUALIFIED")
    public abstract DisqualifiedActionDto toDto(DisqualifiedAction action);

    @Mapping(target = "type", constant = "START_PILE")
    public abstract CardActionDto toDto(StartPileAction action);

    @Mapping(target = "type", constant = "READY")
    public abstract ReadyActionDto toDto(ReadyAction action);

    @Mapping(target = "type", constant = "UNREADY")
    public abstract UnreadyActionDto toDto(UnreadyAction action);

    @Mapping(target = "type", constant = "DESTROY")
    public abstract DestroyActionDto toDto(DestroyAction action);

    @Mapping(target = "type", constant = "LEADER")
    @Mapping(target = "leader", source = "username")
    public abstract LeaderActionDto toLeaderDto(GamePlayer leader);

    protected PlayerDto mapRegisterPlayer(RegisterAction action, boolean isMe) {
        return isMe ? playerMapper.toPrivateDto(action.player()) : playerMapper.toPublicDto(action.player());
    }
}
