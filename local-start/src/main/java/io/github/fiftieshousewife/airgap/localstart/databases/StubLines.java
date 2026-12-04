package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// One procedure's stub as the lines of the text file the agent reads, after checking it as its schema does: a line a
// fact, its fields separated by tabs, each URL-encoded and a null written \N. "procedure", its name; "parameter", each
// parameter's name and direction, in order; then for each case, "case", a "when" for each value it matches, and its
// answers: "rows", the columns' names and types, then a "row" for each row's values; or "error", the code and message.
// A number is written as it reads, without a decimal point if it has no fraction.
final class StubLines {

    static final String NULL = "\\N";
    private static final List<String> KEYS = Arrays.asList("$schema", "procedure", "parameters", "cases");
    private static final List<String> DIRECTIONS = Arrays.asList("in", "out", "inout");

    private final List<String> lines = new ArrayList<>();
    private final List<String> ins = new ArrayList<>();

    private StubLines() {
    }

    static List<String> of(final Map<?, ?> stub) {
        Values.onlyKnown(stub, KEYS, "the stub");
        final StubLines written = new StubLines();
        written.add("procedure", required(stub, "procedure"));
        for (final Object parameter : list(stub, "parameters")) {
            written.addParameter(Values.object(parameter, "a parameter"));
        }
        for (final Object each : list(stub, "cases")) {
            written.addCase(Values.object(each, "a case"));
        }
        return written.lines;
    }

    private void addParameter(final Map<?, ?> parameter) {
        final String name = required(parameter, "name");
        final String direction = required(parameter, "direction");
        if (!DIRECTIONS.contains(direction)) {
            throw new IllegalArgumentException("parameter " + name + "'s direction should be one of " + DIRECTIONS);
        }
        if (!"out".equals(direction)) {
            ins.add(name);
        }
        add("parameter", name, direction);
    }

    private void addCase(final Map<?, ?> given) {
        add("case");
        final Map<?, ?> when = given.containsKey("when") ? Values.object(given.get("when"), "a case's when")
                : Collections.emptyMap();
        when.forEach((name, value) -> {
            if (!ins.contains(String.valueOf(name))) {
                throw new IllegalArgumentException("a case's when names " + name + ", no in parameter: " + ins);
            }
            add("when", String.valueOf(name), text(value));
        });
        for (final Object answer : list(given, "answers")) {
            addAnswer(Values.object(answer, "an answer"));
        }
    }

    private void addAnswer(final Map<?, ?> answer) {
        if (answer.containsKey("error")) {
            addError(Values.object(answer.get("error"), "an error"));
            return;
        }
        final Map<?, ?> rows = Values.object(answer.get("rows"), "an answer's rows");
        final List<String> columns = new ArrayList<>();
        for (final Object column : list(rows, "columns")) {
            final List<?> pair = (List<?>) column;
            columns.add(String.valueOf(pair.get(0)));
            columns.add(String.valueOf(pair.get(1)));
        }
        add("rows", columns.toArray(new String[0]));
        for (final Object row : list(rows, "values")) {
            addRow((List<?>) row, columns.size() / 2);
        }
    }

    private void addError(final Map<?, ?> error) {
        if (!(error.get("code") instanceof Number)) {
            throw new IllegalArgumentException("an error's code should be a number");
        }
        add("error", text(error.get("code")), required(error, "message"));
    }

    private void addRow(final List<?> row, final int columns) {
        if (row.size() != columns) {
            throw new IllegalArgumentException("a row has " + row.size() + " values for " + columns + " columns");
        }
        add("row", row.stream().map(StubLines::text).toArray(String[]::new));
    }

    private static String required(final Map<?, ?> object, final String name) {
        final String value = Values.text(object, name, null);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("it has no " + name);
        }
        return value;
    }

    private static List<?> list(final Map<?, ?> object, final String name) {
        if (!(object.get(name) instanceof List)) {
            throw new IllegalArgumentException(name + " should be a list");
        }
        return (List<?>) object.get(name);
    }

    // A value as written: a number without a decimal point if it has no fraction; null for a null
    static String text(final Object value) {
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return value == null ? null : value.toString();
    }

    private void add(final String kind, final String... fields) {
        final StringBuilder line = new StringBuilder(kind);
        for (final String field : fields) {
            line.append('\t').append(field == null ? NULL : encoded(field));
        }
        lines.add(line.toString());
    }

    private static String encoded(final String field) {
        try {
            return URLEncoder.encode(field, "UTF-8");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException(never);
        }
    }
}
