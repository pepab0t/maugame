package dev.cerios.maugame.mauengine.player;

import dev.cerios.maugame.mauengine.game.LeaderListener;
import dev.cerios.maugame.mauengine.game.action.Action;
import dev.cerios.maugame.mauengine.game.action.ActionListener;
import dev.cerios.maugame.mauengine.game.action.DisqualifiedAction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

public interface ActionPublisher {

    void publish(Action action);

    void publish(Action action, Player recipient);

    void publishExcluding(Action action, Player excluded);

    void publishLeader(Player leader);

    void publishLeader(Player leader, Player recipient);
}

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ActionPublisherImpl implements ActionPublisher {

    private final ActionListener actionListener;
    private final LeaderListener leaderListener;
    private final Supplier<Collection<Player>> players;

    public void publish(Action action) {
        actionListener.accept(action, recipientsOf(action));
    }

    public void publish(Action action, Player recipient) {
        actionListener.accept(action, List.of(recipient.getPlayerId()));
    }

    public void publishExcluding(Action action, Player excluded) {
        var recipients = recipientsOf(action).stream()
            .filter(id -> !id.equals(excluded.getPlayerId()))
            .toList();
        actionListener.accept(action, recipients);
    }

    public void publishLeader(Player leader) {
        leaderListener.accept(leader, humanPlayerIds());
    }

    public void publishLeader(Player leader, Player recipient) {
        leaderListener.accept(leader, List.of(recipient.getPlayerId()));
    }

    private List<String> recipientsOf(Action action) {
        if (action instanceof DisqualifiedAction disqualified)
            return List.of(disqualified.getPlayer().getPlayerId());
        return humanPlayerIds();
    }

    private List<String> humanPlayerIds() {
        return players.get().stream()
            .filter(p -> !(p instanceof NpcPlayer))
            .map(Player::getPlayerId)
            .toList();
    }
}
