package dev.cerios.maugame.websocket.dto.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@EqualsAndHashCode(callSuper = true)
public class GameIdActionDto extends ActionDto {
    private final String gameId;

    public GameIdActionDto(ActionType type, String gameId) {
        super(type);
        this.gameId = gameId;
    }
}
