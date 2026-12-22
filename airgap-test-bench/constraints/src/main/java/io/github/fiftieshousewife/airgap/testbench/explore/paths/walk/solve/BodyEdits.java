package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The body held, read by a field's path and changed in a copy, and a date written as the body sends dates
final class BodyEdits {

    private static final Object MISSING = new Object();
    private static final List<Class<?>> KINDS = Arrays.asList(Number.class, Boolean.class, String.class, List.class,
            Map.class);
    private final Solve s;
    private final Map<String, String[]> partsOf = new HashMap<>();

    BodyEdits(final Solve s) {
        this.s = s;
    }

    Object lookup(final String field, final boolean presence) {
        Object at = s.body;
        for (final String part : parts(field)) {
            at = step(at, part);
            if (at == MISSING) {
                return null;
            }
        }
        return presence ? Boolean.TRUE : at;
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> with(final String field, final Object value, final boolean remove) {
        final Map<String, Object> copy =
                (Map<String, Object>) JsonText.parseKeepingWholeNumbers(JsonWriting.of(s.body));
        final String[] parts = parts(field);
        Object at = copy;
        for (int i = 0; i < parts.length - 1; i++) {
            at = descend((Map<String, Object>) firstItem(at), parts[i]);
        }
        final Map<String, Object> last = (Map<String, Object>) firstItem(at);
        final String part = parts[parts.length - 1];
        if (remove) {
            last.remove(nameOf(part));
        } else {
            last.put(nameOf(part), isItem(part) ? new ArrayList<>(Collections.singletonList(value)) : value);
        }
        return copy;
    }

    // One step down a field's path: into a list's first item, then the member, then, for a part ending in [], the
    // member's first item
    @SuppressWarnings("rawtypes")
    private static Object step(final Object from, final String part) {
        final Object at = firstItem(from);
        if (!(at instanceof Map) || !((Map) at).containsKey(nameOf(part))) {
            return MISSING;
        }
        final Object member = ((Map) at).get(nameOf(part));
        return isItem(part) ? firstOrMissing(member) : member;
    }

    @SuppressWarnings("rawtypes")
    private static Object firstOrMissing(final Object member) {
        return member instanceof List && !((List) member).isEmpty() ? ((List) member).get(0) : MISSING;
    }

    // The member a part of the path names, made as an object, or as a list of one object, where it isn't one; a list
    // of objects is kept, as a step into it is into its first item
    @SuppressWarnings("unchecked")
    private static Object descend(final Map<String, Object> m, final String part) {
        final Object next = m.get(nameOf(part));
        if (!isItem(part)) {
            return firstItem(next) instanceof Map ? next : put(m, nameOf(part), new LinkedHashMap<>());
        }
        final List<Object> items = next instanceof List ? (List<Object>) next
                : (List<Object>) put(m, nameOf(part), new ArrayList<>());
        if (items.isEmpty()) {
            items.add(new LinkedHashMap<>());
        }
        return items.get(0);
    }

    private static Object put(final Map<String, Object> m, final String name, final Object value) {
        m.put(name, value);
        return value;
    }

    @SuppressWarnings("rawtypes")
    private static Object firstItem(final Object at) {
        return at instanceof List && !((List) at).isEmpty() ? ((List) at).get(0) : at;
    }

    private static boolean isItem(final String part) {
        return part.endsWith("[]");
    }

    private static String nameOf(final String part) {
        return isItem(part) ? part.substring(0, part.length() - 2) : part;
    }

    boolean has(final String field) {
        return lookup(field, true) != null;
    }

    boolean sameKind(final String field, final Object v) {
        final Map<String, Object> now = s.body;
        s.body = s.exampleBody;
        final Object given = lookup(field, false);
        s.body = now;
        return given == null || v == null || kindOf(given).equals(kindOf(v));
    }

    Object asSent(final LocalDate day) {
        if (!(s.body.get("dateFormat") instanceof String)) {
            return day.toString();
        }
        return day.format(DateTimeFormatter.ofPattern((String) s.body.get("dateFormat"),
                localeOf(s.body.getOrDefault("locale", "en"))));
    }

    static Locale localeOf(final Object text) {
        return Locale.forLanguageTag(String.valueOf(text).replace('_', '-'));
    }

    // The JSON kind a value is of: a number, a boolean, text, a list or an object, or none
    private static Optional<Class<?>> kindOf(final Object v) {
        return KINDS.stream()
                .filter(k -> k.isInstance(v))
                .findFirst();
    }

    // A field's path split at each dot, split once for each path, as the solve reads the same few paths many times
    private String[] parts(final String field) {
        return partsOf.computeIfAbsent(field, f -> f.split("\\."));
    }
}
