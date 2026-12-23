package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import io.github.fiftieshousewife.airgap.testbench.explore.record.AgentComparisons;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The comparisons the small lending API's code makes on a request's values, written beside its SQL record as the
// agent writes an application's: by the id of the request being served, with where the comparison is, what compared,
// the getter the value was read by, the value, the items it was looked for among and the outcome
public final class ComparisonRecord {

    private final AgentComparisons agent;
    private String request;

    ComparisonRecord(final Path record) {
        this.agent = new AgentComparisons(record.getParent());
    }

    // The id of the request being served, or null when it was sent with none
    public void serving(final String request) {
        this.request = request;
    }

    // A request ended, sent with the id or with none: its file of comparisons completed, empty where it made none
    public void ended(final String id) throws IOException {
        if (id != null) {
            agent.ended(id);
        }
        request = null;
    }

    // Whether the value read by the getter is among the items, as a list's contains is, recorded
    public boolean among(final String read, final Object value, final List<String> items) throws IOException {
        final String text = String.valueOf(value);
        final Map<String, Object> compared = compared("contains", read, List.of(text));
        compared.put("among", items);
        return written(compared, items.contains(text));
    }

    // Whether the day read by the getter is after the other, as LocalDate's isAfter is, recorded as ISO text
    public boolean isAfter(final String read, final LocalDate day, final LocalDate other) throws IOException {
        return written(compared("isAfter", read, List.of(day.toString(), other.toString())), day.isAfter(other));
    }

    // Whether the number read by the getter equals the other, as Integer's equals is, recorded as plain numbers
    public boolean equalTo(final String read, final Object value, final String other) throws IOException {
        final BigDecimal number = number(value);
        return written(compared("equals", read, List.of(number.toPlainString(), other)),
                number.compareTo(new BigDecimal(other)) == 0);
    }

    // Whether the number read by the getter is greater than the other, as a jump on two ints ordered is, recorded
    // with the relation it tests
    public boolean greater(final String read, final Object value, final Object other) throws IOException {
        final BigDecimal number = number(value);
        final BigDecimal than = number(other);
        final Map<String, Object> compared = compared("intOrder", read,
                List.of(number.toPlainString(), than.toPlainString()));
        compared.put("relation", "gt");
        return written(compared, number.compareTo(than) > 0);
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

    // The comparison written with its outcome, which it returns
    private boolean written(final Map<String, Object> compared, final boolean outcome) throws IOException {
        if (request != null) {
            final StackTraceElement caller = new Throwable().getStackTrace()[2];
            final Map<String, Object> line = new LinkedHashMap<>();
            line.put("at", String.format(Locale.ROOT, "%s.%s:%d", caller.getClassName(), caller.getMethodName(),
                    caller.getLineNumber()));
            line.putAll(compared);
            line.put("outcome", String.valueOf(outcome));
            agent.kept(request, line);
        }
        return outcome;
    }
}
