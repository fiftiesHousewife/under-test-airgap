package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// What a method run returned, as an answer that can be sent back: a plain value, a date, else the object's class and
// text
final class Results {

    private static final List<Class<?>> PLAIN = Arrays.asList(String.class, Number.class, Boolean.class,
            Character.class);

    private Results() {
    }

    static Map<String, Object> of(final Object result) {
        if (result == null || PLAIN.stream().anyMatch(type -> type.isInstance(result))) {
            return Collections.singletonMap("value", result instanceof Character ? String.valueOf(result) : result);
        }
        if (result instanceof LocalDate) {
            return Collections.singletonMap("date", result.toString());
        }
        final Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("object", result.getClass().getName());
        answer.put("text", String.valueOf(result));
        return answer;
    }
}
