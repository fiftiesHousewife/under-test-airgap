package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.recorded.BoundValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ReadValue;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// In a local start, a line of the SQL record for each run of a statement on a stand-in, with the values bound to it
// and the rows it changed, and one for each result read, with its rows and the values the application read; so the
// explorer can tell which field reached which column, and which lookup found nothing. Never in any other run, whose
// data may be real. A statement whose text names a password or a secret has none of its values written, and a column
// so named none of its own.
final class SqlValues {

    private static final List<String> SECRETS = Arrays.asList("passw", "pwd", "secret");

    private SqlValues() {
    }

    static void executed(final SqlFile into, final String id, final Execution execution) {
        if (id == null || !into.isLocalStart()) {
            return;
        }
        final boolean secret = isSecret(execution.getSql());
        final Json line = new Json().field("line", "values").field("id", id).field("how", execution.getHow())
                .field("thread", Thread.currentThread().getName()).flag("withheld", secret)
                .objects("values", secret ? null : bound(execution.getValues()));
        into.append((execution.getUpdated() < 0 ? line : line.number("updated", execution.getUpdated())).toString());
    }

    static void read(final SqlFile into, final String id, final ResultRead read) {
        if (id == null || !into.isLocalStart()) {
            return;
        }
        into.append(new Json().field("line", "rows").field("id", id).field("made", read.getMade())
                .field("thread", Thread.currentThread().getName()).number("rows", read.getRows())
                .flag("whole", read.isWhole()).objects("read", readValues(read.getValues())).toString());
    }

    private static List<Json> bound(final List<BoundValue> values) {
        return values.stream().map(value -> new Json().number("position", value.getPosition())
                .field("type", value.getType()).field("value", value.getValue())).collect(Collectors.toList());
    }

    private static List<Json> readValues(final List<ReadValue> values) {
        return values.stream().map(value -> new Json().field("column", value.getColumn())
                .field("type", value.getType()).field("value", isSecret(value.getColumn()) ? null : value.getValue()))
                .collect(Collectors.toList());
    }

    private static boolean isSecret(final String text) {
        final String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        return SECRETS.stream().anyMatch(lower::contains);
    }
}
