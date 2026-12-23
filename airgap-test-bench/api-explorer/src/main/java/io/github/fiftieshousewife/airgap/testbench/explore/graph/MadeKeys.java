package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.record.Got;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import io.github.fiftieshousewife.airgap.testbench.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader.Recorded;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SqlNames;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.StatementReader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// The key of each row a request's INSERTs made, by table, its schema left out: the key the INSERT generated, as the
// SQL record holds it after the statement on the same thread, the first row's of each table. Where the INSERT
// generated several columns, the key is the one named id. A table more than one thread inserted into has no key, as
// which row is the request's isn't known
final class MadeKeys {

    private final Map<String, Ran> last = new HashMap<>();
    private final Map<String, Map<String, String>> byThread = new LinkedHashMap<>();

    private MadeKeys() {
    }

    static Map<String, String> of(final List<Recorded> recorded) {
        final MadeKeys made = new MadeKeys();
        recorded.forEach(made::read);
        return made.byThread.entrySet()
                .stream()
                .filter(e -> e.getValue().size() == 1)
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().values().iterator().next(),
                        (first, ignoredLater) -> first, LinkedHashMap::new));
    }

    private void read(final Recorded each) {
        if (each instanceof Ran) {
            last.put(each.getThread() + each.getSql(), (Ran) each);
        } else if (each instanceof Got && ((Got) each).isGeneratedKeys()) {
            keyed(last.get(each.getThread() + each.getSql()), (Got) each);
        }
    }

    private void keyed(final Ran ran, final Got got) {
        final Optional<String> key = keyOf(got.getValues());
        final Optional<String> table = ran == null || !ran.isChanging() ? Optional.empty() : insertedInto(ran);
        if (key.isPresent() && table.isPresent()) {
            byThread.computeIfAbsent(table.get(), ignoredTable -> new LinkedHashMap<>())
                    .putIfAbsent(ran.getThread(), key.get());
        }
    }

    private static Optional<String> keyOf(final List<ReadValue> generated) {
        if (generated.size() == 1) {
            return Optional.ofNullable(generated.get(0).getText());
        }
        return generated.stream()
                .filter(v -> "id".equals(unqualified(v.getColumn())))
                .map(ReadValue::getText)
                .findFirst();
    }

    private static Optional<String> insertedInto(final Ran ran) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        return "insert".equals(read.getKind()) && !read.getTables().isEmpty()
                ? Optional.of(unqualified(read.getTables().get(0)))
                : Optional.empty();
    }

    // A table's or column's name without what it is qualified by, as a schema's name, plain and in lower case
    private static String unqualified(final String name) {
        final String plain = SqlNames.plain(name == null ? "" : name);
        return plain.substring(plain.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
