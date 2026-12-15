package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

// On the loop's stand-in, a table a statement ran on without error, and none was rejected for lacking, was already
// there: the dialect's own, such as Oracle's DATABASE_PROPERTIES, or one the application made. H2's codes for a
// missing table hold only for a record made on the loop's stand-in.
final class ExistingTables {

    private ExistingTables() {
    }

    static Set<String> on(final Recorded recorded) {
        final Set<String> ranOn = new TreeSet<>();
        final Set<String> missing = new TreeSet<>();
        recorded.getStatements().forEach((id, statement) -> {
            final Set<String> into = recorded.getRejectedForMissingTable().contains(id) ? missing
                    : recorded.getRejected().contains(id) ? new TreeSet<>() : ranOn;
            StatementReader.read(statement.getSql()).getTables()
                    .forEach(table -> into.add(table.toLowerCase(Locale.ROOT)));
        });
        ranOn.removeAll(missing);
        return ranOn;
    }
}
