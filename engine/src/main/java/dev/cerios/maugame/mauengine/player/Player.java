package dev.cerios.maugame.mauengine.player;

import dev.cerios.maugame.mauengine.card.Card;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ToString(onlyExplicitlyIncluded = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Player implements GamePlayer {
    @Getter
    @ToString.Include
    @EqualsAndHashCode.Include
    private final String playerId;
    @Getter
    @ToString.Include
    @EqualsAndHashCode.Include
    private final String username;
    @Getter
    private final UUID gameId;

    @Getter
    private boolean finished = false;
    @Getter
    private final List<Card> hand = new ArrayList<>();

    Player(String playerId, String username, UUID gameId) {
        this.playerId = playerId;
        this.username = username;
        this.gameId = gameId;
    }

    void deactivate() {
        if (!finished) {
            finished = true;
        }
    }

    void activate() {
        finished = false;
    }
}
