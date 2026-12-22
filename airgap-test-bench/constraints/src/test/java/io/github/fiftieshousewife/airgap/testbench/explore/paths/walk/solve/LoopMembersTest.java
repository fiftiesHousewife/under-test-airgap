package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Round;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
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

    private static Object heldInPass(final String body, final int pass) {
        final Solve s = Sessions.on(body);
        final Rounds rounds = Rounds.NONE.round(Round.builder()
                .item(Each.item(ALLOWED, "loop"))
                .pass(pass)
                .outer(Collections.emptyMap())
                .build());
        return s.merges.members.items.within(rounds, () -> s.merges.holds(matchesAnItem()));
    }

    @Test
    @DisplayName("A condition on a loop's item is judged on the item of the run's pass, and undecided in no pass")
    void judgesTheItemOfThePass() {
        assertAll(
                () -> assertThat(heldInPass("{\"flag\":\"false\"}", 1)).isEqualTo(Boolean.TRUE),
                () -> assertThat(heldInPass("{\"flag\":\"false\"}", 0)).isEqualTo(Boolean.FALSE),
                () -> assertThat(Sessions.on("{\"flag\":\"false\"}").merges.holds(matchesAnItem()))
                        .isSameAs(Solve.UNKNOWN),
                () -> assertThat(heldInPass("{\"flag\":\"false\"}", 2)).isSameAs(Solve.UNKNOWN));
    }
}
