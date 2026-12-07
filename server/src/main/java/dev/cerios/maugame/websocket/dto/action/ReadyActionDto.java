package dev.cerios.maugame.websocket.dto.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReadyActionDto extends ActionDto {
    private final String username;

    public ReadyActionDto(ActionType type, String username) {
        super(type);
        this.username = username;
    }
}
