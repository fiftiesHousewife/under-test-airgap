package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The comparisons the small lending API's code makes on a request's values, written beside its SQL record as the
// agent writes an application's: by the id of the request being served, with where the comparison is, what compared,
// the getter the value was read by, the value and the items it was looked for among
public final class ComparisonRecord {

    private final Path file;
    private String request;

    ComparisonRecord(final Path record) {
        this.file = record.resolveSibling("calls-comparisons.jsonl");
    }

    // The id of the request being served, or null when it was sent with none
    public void serving(final String request) {
        this.request = request;
    }

    // Whether the value read by the getter is among the items, as a list's contains is, recorded
    public boolean among(final String read, final Object value, final List<String> items) throws IOException {
        final String text = String.valueOf(value);
        final Map<String, Object> compared = compared("contains", read, List.of(text));
        compared.put("among", items);
        write(compared);
        return items.contains(text);
    }

    // Whether the day read by the getter is after the other, as LocalDate's isAfter is, recorded as ISO text
    public boolean isAfter(final String read, final LocalDate day, final LocalDate other) throws IOException {
        write(compared("isAfter", read, List.of(day.toString(), other.toString())));
        return day.isAfter(other);
    }

    // Whether the number read by the getter equals the other, as Integer's equals is, recorded as plain numbers
    public boolean equalTo(final String read, final Object value, final String other) throws IOException {
        final BigDecimal number = number(value);
        write(compared("equals", read, List.of(number.toPlainString(), other)));
        return number.compareTo(new BigDecimal(other)) == 0;
    }

    // Whether the number read by the getter is greater than the other, as two ints ordered are, recorded
    public boolean greater(final String read, final Object value, final Object other) throws IOException {
        final BigDecimal number = number(value);
        final BigDecimal than = number(other);
        write(compared("intOrder", read, List.of(number.toPlainString(), than.toPlainString())));
        return number.compareTo(than) > 0;
    }

    private static BigDecimal number(final Object value) {
        return new BigDecimal(String.valueOf(value)).stripTrailingZeros();
    }

    private static Map<String, Object> compared(final String kind, final String read, final List<String> values) {
        final Map<String, Object> compared = new LinkedHashMap<>();
        compared.put("kind", kind);
        compared.put("read", read);
        compared.put("values", values);
        return compared;
    }

    private void write(final Map<String, Object> compared) throws IOException {
        if (request != null) {
            final StackTraceElement caller = new Throwable().getStackTrace()[2];
            final Map<String, Object> line = new LinkedHashMap<>();
            line.put("id", request);
            line.put("at", String.format(Locale.ROOT, "%s.%s:%d", caller.getClassName(), caller.getMethodName(),
                    caller.getLineNumber()));
            line.putAll(compared);
            Files.write(file, (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }
}
