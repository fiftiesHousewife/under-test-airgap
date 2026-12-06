package io.github.fiftieshousewife.airgap.localstart.procedures;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A drafted stub's parameters, from a call in the SQL record: one for each placeholder but a function's returned value,
// named as EXEC names it or by its position. Each the application set is an in parameter, typed by its setter; one it
// never set is an out parameter; a literal is an in parameter, typed by its kind.
final class DraftParameters {

    private static final String PARAM = "param";
    private static final Map<String, String> TYPES = new HashMap<>();

    static {
        final String[][] setters = {{"setInt", "integer"}, {"setLong", "bigint"}, {"setShort", "smallint"},
            {"setString", "varchar"}, {"setNString", "varchar"}, {"setBigDecimal", "numeric"}, {"setDouble", "double"},
            {"setFloat", "real"}, {"setBoolean", "boolean"}, {"setDate", "date"}, {"setTime", "time"},
            {"setTimestamp", "timestamp"}, {"setBytes", "varbinary"}, {"string", "varchar"}, {"number", "numeric"}};
        for (final String[] setter : setters) {
            TYPES.put(setter[0], setter[1]);
        }
    }

    private DraftParameters() {
    }

    // setters holds each bound placeholder's setter, by its position among those the application wrote
    static List<Map<String, Object>> of(final Map<?, ?> call, final Map<Integer, String> setters) {
        final List<String> evidence = evidenceOf(Values.texts(call, "placeholders"), setters);
        final List<String> arguments = Boolean.TRUE.equals(call.get("function")) && !evidence.isEmpty()
                ? evidence.subList(1, evidence.size()) : evidence;
        final List<String> names = Values.texts(call, "argument_names");
        final List<Map<String, Object>> parameters = new ArrayList<>();
        for (int at = 0; at < arguments.size(); at++) {
            parameters.add(parameter(nameOf(names, at), arguments.get(at)));
        }
        return parameters;
    }

    // Each placeholder's setter, by its position among those the application wrote, or null if never set; or the kind
    // of the literal it stands for
    private static List<String> evidenceOf(final List<String> kinds, final Map<Integer, String> setters) {
        final List<String> evidence = new ArrayList<>();
        int position = 0;
        for (final String kind : kinds) {
            if (PARAM.equals(kind)) {
                position++;
                evidence.add(setters.get(position));
            } else {
                evidence.add(kind);
            }
        }
        return evidence;
    }

    private static String nameOf(final List<String> names, final int argument) {
        return argument < names.size() && !names.get(argument).isEmpty() ? names.get(argument) : "p" + (argument + 1);
    }

    // An in parameter for a setter or a literal's kind, typed where it says a type; an out parameter for none
    private static Map<String, Object> parameter(final String name, final String setter) {
        final Map<String, Object> parameter = new LinkedHashMap<>();
        parameter.put("name", name);
        parameter.put("direction", setter == null ? "out" : "in");
        if (TYPES.containsKey(setter)) {
            parameter.put("type", TYPES.get(setter));
        }
        return parameter;
    }
}
