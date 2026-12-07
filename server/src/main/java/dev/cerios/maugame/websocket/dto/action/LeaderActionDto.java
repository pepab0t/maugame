package dev.cerios.maugame.websocket.dto.action;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class LeaderActionDto extends ActionDto {

    private final String leader;

    public LeaderActionDto(ActionType type, String leader) {
        super(type);
        this.leader = leader;
    }
}
