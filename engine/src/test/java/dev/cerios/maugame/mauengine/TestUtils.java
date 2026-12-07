package dev.cerios.maugame.mauengine;

import dev.cerios.maugame.mauengine.game.GamePlayer;
import dev.cerios.maugame.mauengine.game.LeaderListener;
import dev.cerios.maugame.mauengine.game.action.Action;
import dev.cerios.maugame.mauengine.game.action.ActionListener;
import lombok.Getter;

import java.util.*;

public class TestUtils {

    public final static ActionListener VOID_LISTENER = (_, _) -> {};

    public static Object getField(Object object, String fieldName) throws Exception {
        var field = object.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(object);
    }

    public static <T> void setField(T obj, String fieldName, Object value) throws Exception {
        var fieldToSet = obj.getClass().getDeclaredField(fieldName);
        fieldToSet.setAccessible(true);
        fieldToSet.set(obj, value);
    }

    public static ActionCollector createCollector() {
        return new ActionCollector();
    }

    public static class ActionCollector {
        private final List<Action> actions = Collections.synchronizedList(new LinkedList<>());
        private final Map<Action, List<String>> recipients = Collections.synchronizedMap(new IdentityHashMap<>());
        @Getter
        private final ActionListener listener = (action, recipientIds) -> {
            actions.add(action);
            recipients.put(action, recipientIds);
        };
        private final List<LeaderEvent> leaderEvents = Collections.synchronizedList(new LinkedList<>());
        @Getter
        private final LeaderListener leaderListener =
            (leader, recipientIds) -> leaderEvents.add(new LeaderEvent(leader, recipientIds));

        private ActionCollector() {}

        public List<Action> getActions() {
            return List.copyOf(actions);
        }

        public <T extends Action> List<T> getActions(Class<T> type) {
            return getActions().stream().filter(type::isInstance).map(type::cast).toList();
        }

        public List<String> getRecipients(Action action) {
            return recipients.get(action);
        }

        public List<LeaderEvent> getLeaderEvents() {
            return List.copyOf(leaderEvents);
        }

        public void clear() {
            actions.clear();
            recipients.clear();
            leaderEvents.clear();
        }
    }

    public record LeaderEvent(GamePlayer leader, List<String> recipientIds) {
    }
}
