package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CompactedTest {

    @Test
    @DisplayName("A field read off a term that holds no body or parameter keeps that term as a shared reference")
    void sharesReceiversThatHoldNoBody() {
        final Term receiver = call(new Const("a"));
        final Term compacted = Compacted.compact(new FieldRead("f", receiver), 0);
        assertAll(
                () -> assertThat(((FieldRead) compacted).getReceiver()).isInstanceOf(Shared.class),
                () -> assertThat(((Shared) ((FieldRead) compacted).getReceiver()).getOf()).isEqualTo(receiver));
    }

    @Test
    @DisplayName("Reads of the body and of parameters stay as they are, inside calls too")
    void keepsReadsOfTheBody() {
        final Term onBody = new FieldRead("f", field("a"));
        assertAll(
                () -> assertThat(Compacted.compact(onBody, 0)).isEqualTo(onBody),
                () -> assertThat(Compacted.compact(new FieldRead("f", new Param(1)), 0))
                        .isEqualTo(new FieldRead("f", new Param(1))),
                () -> assertThat(Compacted.compact(call(onBody, new Param(2)), 0))
                        .isEqualTo(call(onBody, new Param(2))),
                () -> assertThat(Compacted.compact(null, 0)).isNull());
    }
}
