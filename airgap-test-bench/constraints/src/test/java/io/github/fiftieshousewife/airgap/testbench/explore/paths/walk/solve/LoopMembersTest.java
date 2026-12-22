package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoopMembersTest {

    private static final Term ALLOWED = CallTo.builder()
            .owner("java/util/Arrays")
            .name("asList")
            .descriptor("([Ljava/lang/Object;)Ljava/util/List;")
            .arguments(Collections.singletonList(CallTo.builder()
                    .owner("java/lang/String")
                    .name("split")
                    .descriptor("(Ljava/lang/String;)[Ljava/lang/String;")
                    .receiver(new Const("true,false"))
                    .arguments(Collections.singletonList(new Const(",")))
                    .build()))
            .build();

    private static List<List<Condition>> matchesAnItem() {
        final Term equal = CallTo.builder()
                .owner("java/lang/String")
                .name("equals")
                .descriptor("(Ljava/lang/Object;)Z")
                .receiver(Each.item(ALLOWED, "loop"))
                .arguments(Collections.singletonList(field("flag")))
                .build();
        return Collections.singletonList(Collections.singletonList(new Condition("!=", equal, new Const(0))));
    }

    @Test
    @DisplayName("A condition on a loop's item holds where a later item meets it, each item judged on its own")
    void judgesEachItemOnItsOwn() {
        final Solve s = Sessions.on("{\"flag\":\"false\"}");
        assertAll(
                () -> assertThat(s.merges.holds(matchesAnItem())).isEqualTo(Boolean.TRUE),
                () -> assertThat(s.evaluating.eval(Each.item(ALLOWED, "loop"))).isSameAs(Solve.UNKNOWN),
                () -> assertThat(Sessions.on("{\"flag\":\"no\"}").merges.holds(matchesAnItem()))
                        .isEqualTo(Boolean.FALSE));
    }
}
