package dev.cerios.maugame.websocket.mapper;

import dev.cerios.maugame.mauengine.card.Card;
import dev.cerios.maugame.mauengine.card.CardType;
import dev.cerios.maugame.mauengine.card.Color;
import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.game.action.DrawAction;
import dev.cerios.maugame.mauengine.game.action.PlayersAction;
import dev.cerios.maugame.mauengine.game.action.RegisterAction;
import dev.cerios.maugame.mauengine.player.Player;
import dev.cerios.maugame.websocket.dto.action.ActionType;
import dev.cerios.maugame.websocket.dto.player.PlayerDto;
import dev.cerios.maugame.websocket.dto.player.PlayerPrivateDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ActionMapperTest {

    private static final List<Card> CARDS = List.of(
        new Card(CardType.SEVEN, Color.HEARTS),
        new Card(CardType.ACE, Color.SPADES)
    );

    private ActionMapperImpl mapper;

    @BeforeEach
    void setUp() {
        mapper = new ActionMapperImpl();
        mapper.playerMapper = new PlayerMapperImpl();
    }

    @Test
    void toHiddenDraw_ShouldHaveHiddenDrawTypeAndCardCount() {
        // When
        var dto = mapper.toHiddenDraw(new DrawAction(player("p1", "user1"), CARDS));

        // Then
        assertThat(dto.getType()).isEqualTo(ActionType.HIDDEN_DRAW);
        assertThat(dto.getCount()).isEqualTo(2);
        assertThat(dto.getPlayerDto()).isEqualTo(new PlayerDto("user1"));
    }

    @Test
    void toVisibleDraw_ShouldHaveDrawTypeAndCards() {
        // When
        var dto = mapper.toVisibleDraw(new DrawAction(player("p1", "user1"), CARDS));

        // Then
        assertThat(dto.getType()).isEqualTo(ActionType.DRAW);
        assertThat(dto.getCards()).containsExactlyElementsOf(CARDS);
    }

    @Test
    void toDtoPlayers_ShouldHavePlayersTypeAndUsernames() {
        // Given
        var player1 = mock(Player.class);
        var player2 = mock(Player.class);
        when(player1.getUsername()).thenReturn("user1");
        when(player2.getUsername()).thenReturn("user2");

        // When
        var dto = mapper.toDto(new PlayersAction(List.of(player1, player2)));

        // Then
        assertThat(dto.getType()).isEqualTo(ActionType.PLAYERS);
        assertThat(dto.getPlayers()).containsExactly("user1", "user2");
    }

    @Test
    void toDtoRegister_ShouldExposePlayerIdOnlyToRegisteredPlayer() {
        // Given
        var gameId = UUID.randomUUID();
        var register = new RegisterAction(gameId, player("p1", "user1"));

        // When
        var mine = mapper.toDto(register, true);
        var others = mapper.toDto(register, false);

        // Then
        assertThat(mine.getType()).isEqualTo(ActionType.REGISTER_PLAYER);
        assertThat(mine.getGameId()).isEqualTo(gameId);
        assertThat(mine.getPlayerDto()).isEqualTo(new PlayerPrivateDto("p1", "user1"));
        assertThat(others.getPlayerDto()).isExactlyInstanceOf(PlayerDto.class).isEqualTo(new PlayerDto("user1"));
    }

    @Test
    void toLeaderDto_ShouldHaveLeaderTypeAndUsername() {
        // Given
        var leader = mock(GamePlayer.class);
        when(leader.getUsername()).thenReturn("user1");

        // When
        var dto = mapper.toLeaderDto(leader);

        // Then
        assertThat(dto.getType()).isEqualTo(ActionType.LEADER);
        assertThat(dto.getLeader()).isEqualTo("user1");
    }

    private GamePlayer player(String playerId, String username) {
        var player = mock(GamePlayer.class);
        when(player.getPlayerId()).thenReturn(playerId);
        when(player.getUsername()).thenReturn(username);
        return player;
    }
}
