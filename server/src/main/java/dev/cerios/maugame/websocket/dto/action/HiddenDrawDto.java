package dev.cerios.maugame.websocket.dto.action;

import dev.cerios.maugame.websocket.dto.player.PlayerDto;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@EqualsAndHashCode(callSuper = true)
public class HiddenDrawDto extends PlayerActionDto {
    private final int count;

    public HiddenDrawDto(ActionType type, PlayerDto playerDto, int count) {
        super(type, playerDto);
        this.count = count;
    }
}
