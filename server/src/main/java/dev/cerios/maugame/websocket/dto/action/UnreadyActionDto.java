package dev.cerios.maugame.websocket.dto.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UnreadyActionDto extends ActionDto {
    private final String username;

    public UnreadyActionDto(ActionType type, String username) {
        super(type);
        this.username = username;
    }
}
