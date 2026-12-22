package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FreshObjectsTest {

    private static final String BUILDER = "java/lang/StringBuilder";

    @Test
    @DisplayName("A value built on a new object is built again for each term, as other terms' calls change the object")
    void buildsAValueOnANewObjectAgainForEachTerm() {
        final Solve s = Sessions.on("{}");
        final Term made = CallTo.builder()
                .owner(BUILDER)
                .name("<init>")
                .descriptor("(Ljava/lang/String;)V")
                .receiver(new Made(BUILDER, 0))
                .arguments(Collections.singletonList(new Const("x")))
                .build();
        final Term prefix = appended(made, "y");
        s.evaluating.eval(text(appended(prefix, "z")));
        assertThat(s.evaluating.eval(text(prefix))).isEqualTo("xy");
    }

    private static Term appended(final Term receiver, final String text) {
        return CallTo.builder()
                .owner(BUILDER)
                .name("append")
                .descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;")
                .receiver(receiver)
                .arguments(Collections.singletonList(new Const(text)))
                .build();
    }

    private static Term text(final Term receiver) {
        return CallTo.builder()
                .owner(BUILDER)
                .name("toString")
                .descriptor("()Ljava/lang/String;")
                .receiver(receiver)
                .arguments(Collections.emptyList())
                .build();
    }
}
