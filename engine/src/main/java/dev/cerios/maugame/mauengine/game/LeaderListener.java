package dev.cerios.maugame.mauengine.game;

import java.util.List;

/**
 * Notified when players should learn who leads the lobby. It is not a game action: the leader is announced
 * by the server.
 */
@FunctionalInterface
public interface LeaderListener {

    /**
     * @param leader       current leader of the lobby
     * @param recipientIds copy of ids of the players that should learn about the leader
     */
    void accept(GamePlayer leader, List<String> recipientIds);
}
