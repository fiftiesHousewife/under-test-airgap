package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Comparison;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Reference;
import java.util.ArrayList;
import java.util.List;

// What one statement says of its columns: each column it names, and the type of each one a placeholder is compared
// with or written to, from the setter its value was bound by (setNull's SQL type the strongest) or the literal's kind.
// Text, and anything in a LIKE comparison, is weaker evidence, since the database converts it: an application may
// bind text to a date or number column (Books-Management-System writes its dates as text).
final class StatementEvidence {

    private final Recorded recorded;
    private final Resolver resolver;

    StatementEvidence(final Recorded recorded, final Resolver resolver) {
        this.recorded = recorded;
        this.resolver = resolver;
    }

    void add(final String id, final ReadStatement read) {
        for (final Reference reference : read.getReferences()) {
            resolver.column(read, reference);
        }
        for (final Comparison comparison : read.getComparisons()) {
            final InferredColumn column = resolver.column(read, comparison.getColumn());
            if (column != null) {
                compared(recorded.getStatements().get(id), id, comparison).forEach(column::add);
            }
        }
    }

    private List<Evidence> compared(final RecordedStatement statement, final String id,
            final Comparison comparison) {
        final List<Evidence> evidence = new ArrayList<>();
        final String kind = statement.kindOf(comparison.getPlaceholder());
        final String loosely = comparison.isLoose() ? " in a LIKE" : "";
        if ("param".equals(kind)) {
            for (final String setter : recorded.setters(id, statement.positionOf(comparison.getPlaceholder()))) {
                final String type = SqlTypes.ofSetter(setter);
                evidence.add(new Evidence(setter.startsWith("setNull(") ? Evidence.SQL_TYPE : rank(type, comparison),
                        type, setter + loosely));
            }
        } else {
            final String type = SqlTypes.ofLiteral(kind);
            evidence.add(new Evidence(rank(type, comparison), type, "a " + kind + " literal" + loosely));
        }
        return evidence;
    }

    // Text is weak evidence where a value is compared or written, since databases convert it to dates and numbers
    private static int rank(final String type, final Comparison comparison) {
        return comparison.isLoose() || SqlTypes.TEXT.equals(type) ? Evidence.LOOSE : Evidence.SEEN;
    }
}
