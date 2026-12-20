package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.EnumNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.path;
import static org.assertj.core.api.Assertions.assertThat;

class CandidatesTest {

    private static final Condition A_IS_TEN = new Condition("==", field("a"), new Const(10L));

    @Test
    @DisplayName("A field's candidates are the constant it is compared with and its neighbours, then small numbers")
    void offersTheConstantAndItsNeighbours() {
        assertThat(Sessions.on("{\"a\":10}").edits.values.of(A_IS_TEN, "a"))
                .containsExactly(10L, 11L, 9L, 0L, 1L, 2L, 3L, 4L, true, false, "x");
    }

    @Test
    @DisplayName("A path that is taken is repaired by leaving out its field or setting a value of the example's kind")
    void offersEditsForAPathTaken() {
        assertThat(Sessions.on("{\"a\":10}").edits.candidates(path(A_IS_TEN)).keySet())
                .containsExactly("leave out a", "set a = 10", "set a = 11", "set a = 9", "set a = 0", "set a = 1",
                        "set a = 2", "set a = 3", "set a = 4");
    }

    @Test
    @DisplayName("A condition that fails offers no edits")
    void offersNothingForAConditionThatFails() {
        assertThat(Sessions.on("{\"a\":3}").edits.candidates(path(A_IS_TEN))).isEmpty();
    }

    @Test
    @DisplayName("A field compared with an enum's value is offered each of its names, as written and in lower case")
    void offersAnEnumsNames() {
        final Condition c = new Condition("==", field("day"), CallTo.builder()
                .owner("java/time/DayOfWeek")
                .name("valueOf")
                .descriptor("(Ljava/lang/String;)Ljava/time/DayOfWeek;")
                .receiver(null)
                .arguments(Collections.singletonList(field("day")))
                .build());
        assertThat(EnumNames.of(CandidatesTest.class.getClassLoader(), c))
                .startsWith("monday", "MONDAY", "tuesday", "TUESDAY")
                .hasSize(14);
    }
}
