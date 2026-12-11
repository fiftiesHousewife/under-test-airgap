package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// One procedure's stub as the lines of the text file the agent reads, after checking it as its schema does: a line a
// fact, its fields separated by tabs, each URL-encoded and a null written \N. "procedure", its name; "parameter", each
// parameter's name, direction and type if given, in order; then for each case, "case", a "when" for each in parameter's
// value it matches, an "out" for each out parameter's value, its "status", and its answers: "rows", the columns' names
// and types, an "into" naming the out parameter they are the value of, or "return" for a function's, if any, then a
// "row" for each row's values; or "error", the code and message. A number is written as it reads, without a decimal
// point if it has no fraction.
final class StubLines {

    static final String NULL = "\\N";
    private static final List<String> KEYS = Arrays.asList("$schema", "procedure", "parameters", "cases");
    private static final String RETURN = "return";
    private static final Pattern RETURN_NAME = Pattern.compile("@?" + RETURN, Pattern.CASE_INSENSITIVE);
    private static final List<String> DIRECTIONS = Arrays.asList("in", "out", "inout");

    private final List<String> lines = new ArrayList<>();
    private final List<String> ins = new ArrayList<>();
    private final List<String> outs = new ArrayList<>();

    private StubLines() {
    }

    static List<String> of(final Map<?, ?> stub) {
        Values.onlyKnown(stub, KEYS, "the stub");
        final StubLines written = new StubLines();
        written.add("procedure", StubFields.required(stub, "procedure"));
        for (final Object parameter : StubFields.list(stub, "parameters")) {
            written.addParameter(Values.object(parameter, "a parameter"));
        }
        for (final Object each : StubFields.list(stub, "cases")) {
            written.addCase(Values.object(each, "a case"));
        }
        return written.lines;
    }

    private void addParameter(final Map<?, ?> parameter) {
        final String name = StubFields.required(parameter, "name");
        final String direction = StubFields.required(parameter, "direction");
        notReturn(name);
        if (!DIRECTIONS.contains(direction)) {
            throw new IllegalArgumentException("parameter " + name + "'s direction should be one of " + DIRECTIONS);
        }
        (DIRECTIONS.get(0).equals(direction) ? ins : outs).add(name);
        if ("inout".equals(direction)) {
            ins.add(name);
        }
        addParameterLine(name, direction, StubFields.text(parameter.get("type")));
    }

    private void addParameterLine(final String name, final String direction, final String type) {
        add("parameter", type == null ? new String[] {name, direction} : new String[] {name, direction, type});
    }

    private static void notReturn(final String name) {
        if (RETURN_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("a parameter can't be named " + name + ": into \"return\" names a"
                    + " function's return value");
        }
    }

    private void addCase(final Map<?, ?> given) {
        add("case");
        addNamed("when", given, ins);
        addNamed("out", given, outs);
        if (given.containsKey("status")) {
            add("status", StubFields.text(given.get("status")));
        }
        for (final Object answer : StubFields.list(given, "answers")) {
            addAnswer(Values.object(answer, "an answer"));
        }
    }

    private void addNamed(final String key, final Map<?, ?> given, final Collection<String> parameters) {
        final Map<?, ?> named = given.containsKey(key) ? Values.object(given.get(key), "a case's " + key)
                : Collections.emptyMap();
        final String direction = "when".equals(key) ? "in" : "out";
        named.forEach((name, value) -> {
            if (!parameters.contains(String.valueOf(name))) {
                throw new IllegalArgumentException("a case's " + key + " names " + name + ", no " + direction
                        + " parameter: " + parameters);
            }
            add(key, String.valueOf(name), StubFields.text(value));
        });
    }

    private void addAnswer(final Map<?, ?> answer) {
        if (answer.containsKey("error")) {
            addError(Values.object(answer.get("error"), "an error"));
            return;
        }
        final Map<?, ?> rows = Values.object(answer.get("rows"), "an answer's rows");
        final List<String> columns = new ArrayList<>();
        for (final Object column : StubFields.list(rows, "columns")) {
            final List<?> pair = (List<?>) column;
            columns.add(String.valueOf(pair.get(0)));
            columns.add(String.valueOf(pair.get(1)));
        }
        add("rows", columns.toArray(new String[0]));
        if (rows.containsKey("into")) {
            addInto(StubFields.required(rows, "into"));
        }
        for (final Object row : StubFields.list(rows, "values")) {
            addRow((List<?>) row, columns.size() / 2);
        }
    }

    // "return" is a function's return value, a cursor, which no parameter may be named
    private void addInto(final String name) {
        if (!outs.contains(name) && !RETURN.equals(name)) {
            throw new IllegalArgumentException("rows go into " + name + ", no out parameter: " + outs);
        }
        add("into", name);
    }

    private void addError(final Map<?, ?> error) {
        final Object code = error.get("code");
        if (!(code instanceof Number)) {
            throw new IllegalArgumentException("an error's code should be a number");
        }
        add("error", StubFields.text(code), StubFields.required(error, "message"));
    }

    private void addRow(final List<?> row, final int columns) {
        if (row.size() != columns) {
            throw new IllegalArgumentException("a row has " + row.size() + " values for " + columns + " columns");
        }
        add("row", row.stream().map(StubFields::text).toArray(String[]::new));
    }

    private void add(final String kind, final String... fields) {
        final StringBuilder line = new StringBuilder(kind);
        for (final String field : fields) {
            line.append('\t').append(field == null ? NULL : StubFields.encoded(field));
        }
        lines.add(line.toString());
    }

}
