package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class ConditionKindsTest {

    private static final String SUBMIT = "(Ljava/lang/String;)V";

    @Test
    @DisplayName("A body's checks are a presence, a field against a constant and a JSON value's kind")
    void classifiesTheChecksOfABodysFields() throws AnalyzerException {
        assertThat(kinds(JsonBody.class, "submit"))
                .containsEntry("name.required", EnumSet.of(ConditionKind.PRESENCE))
                .containsEntry("city.blank", EnumSet.of(ConditionKind.FIELD_CONSTANT))
                .containsEntry("line.amount", EnumSet.of(ConditionKind.FIELD_CONSTANT))
                .containsEntry("type.object", EnumSet.of(ConditionKind.FIELD_TYPE, ConditionKind.FIELD_CONSTANT));
    }

    @Test
    @DisplayName("A row read by the body's id is a row that exists, and a field against its column is the row's state")
    void classifiesTheChecksOfARowReadByTheBodysId() throws AnalyzerException {
        assertThat(kinds(Loans.class, "create"))
                .containsEntry("client.not.found", EnumSet.of(ConditionKind.ROW_EXISTS))
                .containsEntry("submitted.before.activation", EnumSet.of(ConditionKind.ROW_STATE));
    }

    private static Map<String, Set<ConditionKind>> kinds(final Class<?> type, final String method)
            throws AnalyzerException {
        final Map<String, Set<ConditionKind>> kinds = new TreeMap<>();
        for (final PathTo path : Analysed.pathsTo(type, method, SUBMIT)) {
            final Set<ConditionKind> each = kinds.computeIfAbsent(path.getSite().code(),
                    ignored -> EnumSet.noneOf(ConditionKind.class));
            path.getConditions().forEach(condition -> each.add(ConditionKinds.of(condition)));
        }
        return kinds;
    }
}
