package dev.cerios.maugame.mauengine.player;

import dev.cerios.maugame.mauengine.game.action.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ActionPublisherImplTest {

    private final UUID gameId = UUID.randomUUID();
    private final Player alice = new Player("alice-id", "alice", gameId);
    private final Player bob = new Player("bob-id", "bob", gameId);
    private final NpcPlayer npc = new NpcPlayer("npc-id", "npc", gameId);

    private final List<Player> players = new ArrayList<>(List.of(alice, bob, npc));
    private final List<Delivery> deliveries = new ArrayList<>();

    private ActionPublisherImpl publisher;

    private record Delivery(Action action, List<String> recipientIds) {
    }

    @BeforeEach
    void setUp() {
        publisher = new ActionPublisherImpl(
            (action, recipientIds) -> deliveries.add(new Delivery(action, recipientIds)),
            () -> players
        );
    }

    @Test
    void publish_ShouldSendToHumanPlayersOnly() {
        // Given
        var action = new LeaderAction("alice");

        // When
        publisher.publish(action);

        // Then
        assertThat(deliveries).containsExactly(new Delivery(action, List.of("alice-id", "bob-id")));
    }

    @Test
    void publish_DisqualifiedActionShouldGoOnlyToDisqualifiedPlayer() {
        // Given
        players.remove(bob);
        var action = new DisqualifiedAction(bob);

        // When
        publisher.publish(action);

        // Then
        assertThat(deliveries).containsExactly(new Delivery(action, List.of("bob-id")));
    }

    @Test
    void publishToRecipient_ShouldSendOnlyToRecipient() {
        // Given
        var action = new PlayersAction(List.copyOf(players));

        // When
        publisher.publish(action, bob);

        // Then
        assertThat(deliveries).containsExactly(new Delivery(action, List.of("bob-id")));
    }

    @Test
    void publishExcluding_ShouldSendToOtherHumanPlayers() {
        // Given
        var action = new UnreadyAction("alice");

        // When
        publisher.publishExcluding(action, bob);

        // Then
        assertThat(deliveries).containsExactly(new Delivery(action, List.of("alice-id")));
    }

    @Test
    void publish_RecipientsShouldNotReflectLaterPlayerChanges() {
        // Given
        publisher.publish(new LeaderAction("alice"));

        // When
        players.add(new Player("carol-id", "carol", gameId));

        // Then
        assertThat(deliveries.getFirst().recipientIds()).containsExactly("alice-id", "bob-id");
    }
}
