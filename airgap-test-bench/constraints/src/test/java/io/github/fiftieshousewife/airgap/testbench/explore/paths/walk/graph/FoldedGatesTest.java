package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Validated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class FoldedGatesTest {

    private static final MethodRef VALIDATED = new MethodRef(Type.getInternalName(Validated.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("A check on a value a fluent builder keeps in a field reads the body's field it was given")
    void readsTheBodysFieldThroughABuilder() {
        assertThat(GraphFixtures.gateBefore(VALIDATED, "java/lang/IllegalArgumentException")
                .map(Condition::toString)).hasValueSatisfying(t -> assertThat(t).contains("body[fixedLength]")
                .doesNotContain("Check"));
    }

    @Test
    @DisplayName("A constant compared with a field the helper reads is the constant's value and the body's field")
    void readsAConstantComparedWithABodyField() {
        assertThat(GraphFixtures.gateBefore(VALIDATED, "java/lang/IllegalStateException")
                .map(Condition::toString)).hasValueSatisfying(t -> assertThat(t).contains("advanced-allocation",
                "body[strategy]").doesNotContain("Helper"));
    }

    @Test
    @DisplayName("Both gates hold only the body, constants and library calls, so are judged with no application")
    void judgesBothGatesOffline() {
        assertThat(Stream.of("java/lang/IllegalArgumentException", "java/lang/IllegalStateException")
                .map(t -> GraphFixtures.gateBefore(VALIDATED, t).map(FoldedGatesTest::judged)))
                .allSatisfy(t -> assertThat(t).hasValueSatisfying(x -> assertThat(x).startsWith("true")));
    }

    private static String judged(final Condition c) {
        final Walker w = WalkFixtures.walker();
        final Predicate<String> isApplication = owner -> w.node(owner) != null;
        return Offline.decides(c, isApplication) + " " + Offline.blocking(c, isApplication)
                .map(Object::toString)
                .orElse("") + " in " + c;
    }
}
