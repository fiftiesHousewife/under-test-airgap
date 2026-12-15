package io.github.fiftieshousewife.airgap.testbench.procedures;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The calls of an Oracle block of several, each as a line of the SQL record naming one call: its procedure, the
// block's dialect and id, the block's placeholders its own arguments take, and how many of the block's set
// placeholders come before its first, so a setter's position can be read as its own
final class BlockCalls {

    static final String SET_BEFORE = "set_before";

    private static final String PARAM = "param";

    private BlockCalls() {
    }

    static List<Map<String, Object>> of(final Map<?, ?> line) {
        final List<String> kinds = Values.texts(line, "placeholders");
        final List<Map<String, Object>> calls = new ArrayList<>();
        int at = 0;
        for (final Object each : list(line.get("calls"))) {
            final Map<?, ?> call = (Map<?, ?>) each;
            final int arguments = Math.min(Values.number(call, "arguments", 0), kinds.size() - at);
            final Map<String, Object> own = new LinkedHashMap<>();
            own.put("id", line.get("id"));
            own.put("dialect", line.get("dialect"));
            own.put("procedure", call.get("procedure"));
            own.put("placeholders", new ArrayList<>(kinds.subList(at, at + arguments)));
            own.put(SET_BEFORE, Collections.frequency(kinds.subList(0, at), PARAM));
            calls.add(own);
            at += arguments;
        }
        return calls;
    }

    // The setters seen at each of the block's positions, read as the call's own, which starts after those before it
    static Map<Integer, Set<String>> ownSetters(final Map<Integer, Set<String>> setters, final Map<?, ?> call) {
        final int before = Values.number(call, SET_BEFORE, 0);
        final Map<Integer, Set<String>> own = new HashMap<>();
        setters.forEach((position, methods) -> {
            if (position > before) {
                own.put(position - before, methods);
            }
        });
        return own;
    }

    private static List<?> list(final Object value) {
        return value instanceof List ? (List<?>) value : Collections.emptyList();
    }
}
