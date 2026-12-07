package dev.cerios.maugame.websocket.dto.action;

import dev.cerios.maugame.mauengine.card.Card;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

@Getter
@EqualsAndHashCode(callSuper = true)
public class DrawActionDto extends ActionDto {
    private final List<Card> cards;

    public DrawActionDto(ActionType type, List<Card> cards) {
        super(type);
        this.cards = Collections.unmodifiableList(cards);
    }
}
