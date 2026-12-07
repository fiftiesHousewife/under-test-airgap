package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// A call's arguments, each the name of the parameter it is given for, or null where given by position, and its value
// as written; matched to the procedure's parameters, each its name and direction, in order.
final class CallArguments {

    private static final String PLACEHOLDER = "?";

    private final List<String[]> arguments;

    CallArguments(final List<String[]> arguments) {
        this.arguments = new ArrayList<>(arguments);
    }

    List<String> written() {
        final List<String> values = new ArrayList<>();
        arguments.forEach(argument -> values.add(argument[1]));
        return values;
    }

    // The name of the parameter each argument is given for, or "" where given by position
    List<String> names() {
        final List<String> names = new ArrayList<>();
        arguments.forEach(argument -> names.add(argument[0] == null ? "" : argument[0]));
        return names;
    }

    // The position of the parameter each placeholder is given for, in the order the placeholders are written
    List<Integer> placeholderParameters(final List<String[]> parameters) {
        final List<Integer> positions = new ArrayList<>();
        for (int at = 0; at < arguments.size(); at++) {
            final int parameter = parameterOf(at, parameters);
            if (parameter >= 0 && PLACEHOLDER.equals(arguments.get(at)[1])) {
                positions.add(parameter);
            }
        }
        return positions;
    }

    // The value each literal gives, by its parameter's name in lower case
    Map<String, String> literals(final List<String[]> parameters) {
        final Map<String, String> values = new HashMap<>();
        for (int at = 0; at < arguments.size(); at++) {
            final int parameter = parameterOf(at, parameters);
            final String argument = arguments.get(at)[1];
            if (parameter >= 0 && !PLACEHOLDER.equals(argument)) {
                values.put(CallText.plainName(parameters.get(parameter)[0]), CallText.literal(argument));
            }
        }
        return values;
    }

    // The position of the parameter the argument is given for, by its name or else its own position; -1 for none
    private int parameterOf(final int at, final List<String[]> parameters) {
        final String name = arguments.get(at)[0];
        if (name == null) {
            return at < parameters.size() ? at : -1;
        }
        for (int each = 0; each < parameters.size(); each++) {
            if (CallText.plainName(parameters.get(each)[0]).equals(CallText.plainName(name))) {
                return each;
            }
        }
        return -1;
    }
}
