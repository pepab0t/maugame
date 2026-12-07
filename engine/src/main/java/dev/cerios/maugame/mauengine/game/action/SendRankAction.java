package dev.cerios.maugame.mauengine.game.action;

import java.util.SequencedCollection;

public record SendRankAction(SequencedCollection<String> playerRank) implements Action {
}
