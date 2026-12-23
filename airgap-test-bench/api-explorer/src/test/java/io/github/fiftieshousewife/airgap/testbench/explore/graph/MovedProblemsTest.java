package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MovedProblemsTest {

    private static final GraphLoop.Ended BOTH_DAYS = ended(days(1L, 2L),
            "{\"errors\":[{\"field\":\"firstDay\",\"message\":\"only.weekly\"}]}");

    @Test
    @DisplayName("Leaving out one of two fields sent together moves its problem to the other")
    void movesAProblemToAnotherField() {
        final GraphLoop.Ended second = ended(days(null, 2L), "{\"errors\":[{\"field\":\"firstDay\","
                + "\"message\":\"mandatory\"},{\"field\":\"secondDay\",\"message\":\"only.weekly\"}]}");
        assertThat(MovedProblems.isMoved(BOTH_DAYS, second)).isTrue();
    }

    @Test
    @DisplayName("A problem that only echoes another value sent for the field is not moved")
    void anEchoedValueMovesNothing() {
        final GraphLoop.Ended earlier = ended(Collections.singletonMap("count", 12L),
                "{\"errors\":[{\"field\":\"count\",\"args\":[{\"value\":12.0}]},{\"field\":\"x\"}]}");
        final GraphLoop.Ended later = ended(Collections.singletonMap("count", 4L),
                "{\"errors\":[{\"field\":\"count\",\"args\":[{\"value\":4}]},{\"field\":\"x\"}]}");
        assertThat(MovedProblems.isMoved(earlier, later)).isFalse();
    }

    @Test
    @DisplayName("An edit goes round a throw where it brings in new problems, on other fields only")
    void goesRoundWhereTheProblemsAreOnOtherFieldsOnly() {
        final Map<String, Object> rule = new LinkedHashMap<>(days(1L, 2L));
        rule.put("rule", 1L);
        assertAll(
                () -> assertThat(MovedProblems.isAround(BOTH_DAYS, ended(rule,
                        "{\"errors\":[{\"field\":\"secondDay\"}]}"))).isTrue(),
                () -> assertThat(MovedProblems.isAround(BOTH_DAYS, ended(rule,
                        "{\"errors\":[{\"field\":\"rule\"}]}"))).isFalse(),
                () -> assertThat(MovedProblems.isAround(BOTH_DAYS, ended(rule,
                        "{\"errors\":[{\"field\":\"firstDay\",\"message\":\"only.weekly\"}]}"))).isFalse());
    }

    private static Map<String, Object> days(final Long first, final Long second) {
        final Map<String, Object> body = new LinkedHashMap<>();
        if (first != null) {
            body.put("firstDay", first);
        }
        body.put("secondDay", second);
        return body;
    }

    private static GraphLoop.Ended ended(final Map<String, Object> body, final String response) {
        return new GraphLoop.Ended(body, new GraphSent("r", 400, response, new Fault("", "Refused", "a.B.c:1"), 0));
    }
}
