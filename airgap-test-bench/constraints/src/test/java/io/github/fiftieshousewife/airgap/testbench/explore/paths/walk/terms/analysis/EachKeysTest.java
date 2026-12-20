package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EachKeysTest {

    private static final Term EACH = new EachKey(field("lines"));

    @Test
    @DisplayName("A term or condition reads each of the body's keys when an each-key term is inside it")
    void findsReadsOfEachKey() {
        EachKeys.forget();
        assertAll(
                () -> assertThat(EachKeys.readsKeys(EACH)).isTrue(),
                () -> assertThat(EachKeys.readsKeys(call(null, EACH))).isTrue(),
                () -> assertThat(EachKeys.readsKeys(new Condition("==", new Const(1L), new FieldRead("f", EACH))))
                        .isTrue(),
                () -> assertThat(EachKeys.readsKeys(new Condition("==", field("a"), new Const(1L)))).isFalse(),
                () -> assertThat(EachKeys.readsKeys("text")).isFalse());
    }
}
