package dev.cerios.maugame.websocket.event;

import dev.cerios.maugame.mauengine.game.GamePlayer;

public record ReconnectEvent(GamePlayer player) {
}
