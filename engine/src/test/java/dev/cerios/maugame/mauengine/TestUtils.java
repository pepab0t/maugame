package dev.cerios.maugame.mauengine;

import dev.cerios.maugame.mauengine.game.action.Action;
import dev.cerios.maugame.mauengine.game.action.ActionListener;
import lombok.Getter;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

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
        @Getter
        private final ActionListener listener = (action, _) -> actions.add(action);

        private ActionCollector() {}

        public List<Action> getActions() {
            return List.copyOf(actions);
        }

        public <T extends Action> List<T> getActions(Class<T> type) {
            return getActions().stream().filter(type::isInstance).map(type::cast).toList();
        }

        public void clear() {
            actions.clear();
        }
    }
}
