package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.recorded.BoundValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ReadValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import io.github.fiftieshousewife.airgap.shared.text.SecretNames;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

// In a local start, a line of the SQL record for each run of a statement on a stand-in, with the values bound to it,
// the values of the literals its shape made placeholders, and the rows it changed or the error code it failed with, and
// one for each result read, with its rows and the values the application read; so the explorer can tell which field
// reached which column, and which lookup found nothing. Never in any other run, whose data may be real. A statement
// whose text names a secret (see SecretNames) has none of its values written, bound, literal or read, and a column so
// named none of its own.
final class SqlValues {

    private SqlValues() {
    }

    static void executed(final SqlFile into, final String id, final Execution execution) {
        if (id == null || !into.isLocalStart()) {
            return;
        }
        final boolean secret = SecretNames.named(execution.getSql());
        final Json line = new Json().field("line", "values").field("id", id).field("how", execution.getHow())
                .field("thread", Thread.currentThread().getName()).flag("withheld", secret)
                .objects("values", secret ? null : bound(execution.getValues()))
                .objects("literals", secret ? null : literals(execution.getLiterals()));
        into.append(ended(line, execution).toString());
    }

    // The rows the run changed, where it gave a count, or the error code it failed with
    private static Json ended(final Json line, final Execution execution) {
        if (execution.getUpdated() >= 0) {
            line.number("updated", execution.getUpdated());
        }
        return execution.getFailed() == 0 ? line : line.number("failed", execution.getFailed());
    }

    static void read(final SqlFile into, final String id, final ResultRead read) {
        if (id == null || !into.isLocalStart()) {
            return;
        }
        final boolean secret = SecretNames.named(read.getSql());
        into.append(new Json().field("line", "rows").field("id", id).field("made", read.getMade())
                .field("thread", Thread.currentThread().getName()).number("rows", read.getRows())
                .flag("whole", read.isWhole()).flag("withheld", secret)
                .objects("read", secret ? null : readValues(read.getValues())).toString());
    }

    private static List<Json> bound(final List<BoundValue> values) {
        return values.stream().map(value -> new Json().number("position", value.getPosition())
                .field("type", value.getType()).field("value", value.getValue())).collect(Collectors.toList());
    }

    // Each literal's value, by its place among the shape's placeholders, from 1
    private static List<Json> literals(final List<String> values) {
        final List<Json> literals = new ArrayList<>();
        for (int at = 0; at < values.size(); at++) {
            if (values.get(at) != null) {
                literals.add(new Json().number("position", at + 1).field("value", values.get(at)));
            }
        }
        return literals;
    }

    private static List<Json> readValues(final List<ReadValue> values) {
        return values.stream().map(value -> new Json().field("column", value.getColumn())
                .field("type", value.getType())
                .field("value", SecretNames.named(value.getColumn()) ? null : value.getValue()))
                .collect(Collectors.toList());
    }
}
