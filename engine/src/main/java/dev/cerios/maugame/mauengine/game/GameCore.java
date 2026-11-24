package dev.cerios.maugame.mauengine.game;

import dev.cerios.maugame.mauengine.card.Card;
import dev.cerios.maugame.mauengine.card.CardManager;
import dev.cerios.maugame.mauengine.card.CardType;
import dev.cerios.maugame.mauengine.card.Color;
import dev.cerios.maugame.mauengine.exception.CardException;
import dev.cerios.maugame.mauengine.exception.MauEngineBaseException;
import dev.cerios.maugame.mauengine.exception.NotSupportedOperation;
import dev.cerios.maugame.mauengine.exception.PlayerMoveException;
import dev.cerios.maugame.mauengine.game.action.*;
import dev.cerios.maugame.mauengine.game.effect.GameEffect;
import dev.cerios.maugame.mauengine.game.effect.GameEffect.DrawEffect;
import dev.cerios.maugame.mauengine.game.effect.GameEffect.SkipEffect;
import dev.cerios.maugame.mauengine.player.*;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import static dev.cerios.maugame.mauengine.game.effect.GameEffect.NoEffect;

@Slf4j
class GameCore {
    private final UUID id;
    private final CardManager cardManager;
    private final PlayerContext playerContext;
    private final ActionPublisher actionPublisher;

    @Getter
    private volatile GameEffect gameEffect = NoEffect.INSTANCE;

    GameCore(
        CardManager cardManager,
        PlayerContext playerContext,
        UUID id
    ) {
        this.id = id;
        this.cardManager = cardManager;
        this.playerContext = playerContext;
        this.actionPublisher = playerContext.getActionPublisher();

        this.playerContext.listenDisqualify(this::restorePlayerCards);
        this.playerContext.listenStartGame(this::start);
    }

    private void restorePlayerCards(Player player) {
        var hand = player.getHand();
        cardManager.addToDeck(hand);
        hand.clear();
    }

    public void performPlayCard(final String playerId, Card card, Color nextColor) throws MauEngineBaseException {
        var players = getRunningState();
        var shouldPlay = true;
        if (!cardManager.isReturnCard(card))
            shouldPlay = players.approveWinCandidates();
        if (shouldPlay)
            players.getPlayerForPlay(playerId, (player) -> playCardInternal(player, card, nextColor));
    }

    public void performPlayCardNoPoke(final String playerId, Card card, Color nextColor) throws MauEngineBaseException {
        var players = getRunningState();
        var shouldPlay = true;
        if (!cardManager.isReturnCard(card))
            shouldPlay = players.approveWinCandidates();
        if (shouldPlay)
            players.getPlayerForPlayWithoutPoke(playerId, (player) -> playCardInternal(player, card, nextColor));
    }

    private boolean playCardInternal(Player player, Card card, Color nextColor)
        throws PlayerMoveException, CardException {
        List<Card> playerHand = player.getHand();
        final int cardIndex = playerHand.indexOf(card);
        if (cardIndex == -1)
            throw new PlayerMoveException("Player does not have in hand: " + card);

        List<Action> actions = new LinkedList<>();

        switch (gameEffect) {
            case GameEffect.DrawEffect(int count) -> {
                if (card.type() != CardType.SEVEN)
                    throw new PlayerMoveException("Illegal card to play %s.".formatted(card));
                if (!cardManager.playCard(card, null))
                    throw new PlayerMoveException("Illegal card to play %s.".formatted(card));
                gameEffect = new GameEffect.DrawEffect(count + 2);
                actions.add(new PlayCardAction(player, card));
            }
            case GameEffect.SkipEffect _ -> {
                if (card.type() != CardType.ACE)
                    throw new PlayerMoveException("Illegal card to play %s.".formatted(card));
                if (!cardManager.playCard(card, null))
                    throw new PlayerMoveException("Illegal card to play %s.".formatted(card));
                actions.add(new PlayCardAction(player, card));
            }
            case NoEffect _ -> {
                if (!cardManager.playCard(card, nextColor))
                    throw new PlayerMoveException("Illegal card to play %s.".formatted(card));
                switch (card.type()) {
                    case ACE -> gameEffect = new GameEffect.SkipEffect();
                    case SEVEN -> gameEffect = new GameEffect.DrawEffect(2);
                }
                actions.add(new PlayCardAction(player, card, nextColor));
            }
        }
        actions.forEach(actionPublisher::publish);
        playerHand.remove(cardIndex);
        return playerHand.isEmpty();
    }

    public void performPass(final String playerId) throws MauEngineBaseException {
        var players = getRunningState();
        if (players.approveWinCandidates())
            players.getPlayerForPlay(playerId, this::passInternal);
    }

    public void performPassNoPoke(final String playerId) throws MauEngineBaseException {
        var players = getRunningState();
        if (players.approveWinCandidates())
            players.getPlayerForPlayWithoutPoke(playerId, this::passInternal);
    }

    private boolean passInternal(Player player) throws CardException {
        switch (gameEffect) {
            case DrawEffect(int count) -> {
                var drawnCards = cardManager.draw(count);
                player.getHand().addAll(drawnCards);
                actionPublisher.publish(new DrawAction(player, drawnCards));
            }
            case SkipEffect _ -> actionPublisher.publish(new PassAction(player));
            case NoEffect _ -> {
                var drawnCard = cardManager.draw();
                player.getHand().add(drawnCard);
                actionPublisher.publish(new DrawAction(player, List.of(drawnCard)));
            }
        }
        gameEffect = NoEffect.INSTANCE;
        return false;
    }

    private void start(UUID gameId) {
        var players = playerContext.getPlayers();
        gameEffect = NoEffect.INSTANCE;
        cardManager.refresh();

        for (Player player : players.getPlayers()) {
            List<Card> drawnCards;
            try {
                drawnCards = cardManager.draw(4);
            } catch (CardException e) {
                throw new IllegalStateException(e);
            }
            player.getHand().addAll(drawnCards);
        }
        var pileCard = cardManager.startPile();

        actionPublisher.publish(new StartAction(gameId.toString()));
        actionPublisher.publish(new StartPileAction(pileCard));
        for (Player player : players.getPlayers()) {
            actionPublisher.publish(new DrawAction(player, List.copyOf(player.getHand())));
        }

        log.info("Game {} started", id);
    }

    public Card getPileCard() {
        return cardManager.peekPile();
    }

    /**
     * Builds a snapshot of the current game state. The snapshot is not published to the action stream,
     * it is up to the caller to deliver it.
     * <p>
     * TODO(reconnect): not used yet, meant to be sent to a reconnecting player (see RECONNECT_TODO.md)
     *
     * @return actions describing the current state, or empty list if the state does not support it
     */
    public List<Action> getCurrentState() {
        List<Action> actions = new LinkedList<>();
        switch (playerContext.getPlayers()) {
            case PlayerRunningState players -> {
                actions.add(new PlayersAction(players.getPlayers()));
                actions.add(new StartAction(id.toString()));
                actions.add(new StartPileAction(getPileCard()));
                for (Player p : players.getPlayers()) {
                    actions.add(new DrawAction(p, List.copyOf(p.getHand())));
                }
                actions.add(new PlayerShiftAction(
                    players.getCurrentPlayer(),
                    players.getLastExpire(players.getCurrentPlayer().getPlayerId())
                ));
                actions.add(new SendRankAction(players.getPlayerRank()));
            }
            case PlayerLobbyState players -> actions.addAll(players.getCurrentState());
            default -> {
            }
        }
        return actions;
    }

    private PlayerRunningState getRunningState() throws NotSupportedOperation {
        if (playerContext.getPlayers() instanceof PlayerRunningState players) {
            return players;
        }
        throw new NotSupportedOperation("No RUNNING state.");
    }
}
