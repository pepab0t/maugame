package dev.cerios.maugame.websocket.dto.action;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DisqualifiedActionDto extends ActionDto {

    private final String message;

    public DisqualifiedActionDto(ActionType type, String message) {
        super(type);
        this.message = message;
    }
}
