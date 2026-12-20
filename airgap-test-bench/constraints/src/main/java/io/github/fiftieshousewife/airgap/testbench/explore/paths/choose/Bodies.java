package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A body changed in one field, a copy each time: the field set, with the objects and arrays above it made if missing,
// or left out, an array's items left out leaving it empty
final class Bodies {

    private Bodies() {
    }

    static Object with(final Object body, final FieldPath field, final Object value) {
        final Object copy = copy(body);
        final Object parent = parentOf(copy, field);
        put(parent, field.last(), value);
        return copy;
    }

    static Object without(final Object body, final FieldPath field) {
        final Object copy = copy(body);
        final Object parent = parentOf(copy, field);
        if (parent instanceof Map) {
            ((Map<?, ?>) parent).remove(field.last());
        } else if (parent instanceof List) {
            ((List<?>) parent).clear();
        }
        return copy;
    }

    @SuppressWarnings("unchecked")
    static Object copy(final Object value) {
        if (value instanceof Map) {
            final Map<String, Object> copy = new LinkedHashMap<>();
            ((Map<String, Object>) value).forEach((name, each) -> copy.put(name, copy(each)));
            return copy;
        }
        if (value instanceof List) {
            final List<Object> copy = new ArrayList<>();
            ((List<Object>) value).forEach(each -> copy.add(copy(each)));
            return copy;
        }
        return value;
    }

    private static Object parentOf(final Object body, final FieldPath field) {
        Object at = body;
        for (int step = 0; step < field.getSteps().size() - 1; step++) {
            at = child(at, field.getSteps().get(step), field.getSteps().get(step + 1));
        }
        return at;
    }

    // The member or first item a step names, made as an object or an array as the next step needs
    @SuppressWarnings("unchecked")
    private static Object child(final Object at, final String step, final String next) {
        final Object made = FieldPath.ITEMS.equals(next) ? new ArrayList<>() : new LinkedHashMap<String, Object>();
        if (FieldPath.ITEMS.equals(step)) {
            return firstItem((List<Object>) at, made);
        }
        final Map<String, Object> members = (Map<String, Object>) at;
        if (!isStructure(members.get(step))) {
            members.put(step, made);
        }
        return members.get(step);
    }

    private static Object firstItem(final List<Object> items, final Object made) {
        if (items.isEmpty() || !isStructure(items.get(0))) {
            items.clear();
            items.add(made);
        }
        return items.get(0);
    }

    private static boolean isStructure(final Object value) {
        return value instanceof Map || value instanceof List;
    }

    @SuppressWarnings("unchecked")
    private static void put(final Object parent, final String step, final Object value) {
        if (parent instanceof List) {
            ((List<Object>) parent).clear();
            ((List<Object>) parent).add(value);
        } else {
            ((Map<String, Object>) parent).put(step, value);
        }
    }
}
