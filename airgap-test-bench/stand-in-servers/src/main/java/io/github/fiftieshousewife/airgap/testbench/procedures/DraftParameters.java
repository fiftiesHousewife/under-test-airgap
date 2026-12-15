package io.github.fiftieshousewife.airgap.testbench.procedures;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// A drafted stub's parameters, from a call in the SQL record: one for each placeholder but a function's returned value,
// named as EXEC names it or by its position. Each the application set is an in parameter, typed by its setter; one it
// registered as an out parameter is an out one, or inout if it set it too; one it never set is an out parameter; a
// literal is an in parameter, typed by its kind. Where it set none, as when preparing the call failed first, nothing is
// known, and each is drafted as an in parameter with no type.
final class DraftParameters {

    private static final String PARAM = "param";
    private static final String UNKNOWN = "";
    private static final String REGISTERED = "registerOutParameter";
    private static final Map<String, String> TYPES = new HashMap<>();

    static {
        final String[][] setters = {{"setInt", "integer"}, {"setLong", "bigint"}, {"setShort", "smallint"},
            {"setString", "varchar"}, {"setNString", "varchar"}, {"setBigDecimal", "numeric"}, {"setDouble", "double"},
            {"setFloat", "real"}, {"setBoolean", "boolean"}, {"setDate", "date"}, {"setTime", "time"},
            {"setTimestamp", "timestamp"}, {"setBytes", "varbinary"}, {"string", "varchar"}, {"number", "numeric"}};
        Arrays.stream(setters).forEach(setter -> TYPES.put(setter[0], setter[1]));
    }

    private DraftParameters() {
    }

    // setters holds the methods each placeholder was set or registered by, by its position among those written
    static List<Map<String, Object>> of(final Map<?, ?> call, final Map<Integer, Set<String>> setters) {
        final List<Set<String>> evidence = evidenceOf(Values.texts(call, "placeholders"), setters);
        final List<Set<String>> arguments = Boolean.TRUE.equals(call.get("function")) && !evidence.isEmpty()
                ? evidence.subList(1, evidence.size()) : evidence;
        final List<String> names = Values.texts(call, "argument_names");
        final List<Map<String, Object>> parameters = new ArrayList<>();
        for (int at = 0; at < arguments.size(); at++) {
            parameters.add(parameter(nameOf(names, at), arguments.get(at)));
        }
        return parameters;
    }

    // Each placeholder's methods, by its position among those the application wrote, or the kind of the literal it
    // stands for; unknown for each where none was set
    private static List<Set<String>> evidenceOf(final List<String> kinds, final Map<Integer, Set<String>> setters) {
        final List<Set<String>> evidence = new ArrayList<>();
        int position = 0;
        for (final String kind : kinds) {
            position += PARAM.equals(kind) ? 1 : 0;
            evidence.add(PARAM.equals(kind) ? methodsAt(setters, position) : Collections.singleton(kind));
        }
        return evidence;
    }

    private static Set<String> methodsAt(final Map<Integer, Set<String>> setters, final int position) {
        return setters.isEmpty() ? Collections.singleton(UNKNOWN)
                : setters.getOrDefault(position, Collections.emptySet());
    }

    private static String nameOf(final List<String> names, final int argument) {
        final String name = argument < names.size() ? names.get(argument) : "";
        return name.isEmpty() ? "p" + (argument + 1) : name;
    }

    // Its direction, and its type where a setter or a literal's kind says one
    private static Map<String, Object> parameter(final String name, final Set<String> methods) {
        final Map<String, Object> parameter = new LinkedHashMap<>();
        final String type = methods.stream().filter(TYPES::containsKey).map(TYPES::get).findFirst().orElse(null);
        parameter.put("name", name);
        parameter.put("direction", directionOf(methods, type != null));
        if (type != null) {
            parameter.put("type", type);
        }
        return parameter;
    }

    // Registered as an out parameter: inout if also set with a type, else out; set: in; neither: out
    private static String directionOf(final Set<String> methods, final boolean typed) {
        if (methods.contains(REGISTERED)) {
            return typed ? "inout" : "out";
        }
        return methods.isEmpty() ? "out" : "in";
    }
}
