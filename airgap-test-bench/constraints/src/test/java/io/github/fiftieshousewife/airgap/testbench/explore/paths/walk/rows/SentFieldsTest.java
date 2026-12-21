package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SentFieldsTest {

    private static final Const ZERO = new Const(0);
    private static final Term HAS_GROUP = new BodyRead(new Const("groupId"), null, "has");
    private static final Condition GROUP_SENT = new Condition("!=", HAS_GROUP, ZERO);
    private static final Condition GROUP_LEFT_OUT = new Condition("==", HAS_GROUP, ZERO);

    @Test
    @DisplayName("A condition holds only when a field is sent if it reads the field's presence, directly or through a"
            + " gate whose other values are false or decided by that presence")
    void readsTheFieldAConditionNeedsSent() {
        final Merge presentOrFalse = new Merge(Arrays.asList(ZERO, HAS_GROUP));
        final Merge oneWhenSent = new Merge(Arrays.asList(new Const(1), ZERO),
                Arrays.asList(onlyWhen(GROUP_SENT), onlyWhen(GROUP_LEFT_OUT)));
        assertAll(
                () -> assertThat(SentFields.of(GROUP_SENT)).isEqualTo("groupId"),
                () -> assertThat(SentFields.of(new Condition("!=", presentOrFalse, ZERO))).isEqualTo("groupId"),
                () -> assertThat(SentFields.of(new Condition("!=", oneWhenSent, ZERO))).isEqualTo("groupId"),
                () -> assertThat(SentFields.of(GROUP_LEFT_OUT)).isNull(),
                () -> assertThat(SentFields.of(new Condition("==", oneWhenSent, ZERO))).isNull());
    }

    private static List<List<Condition>> onlyWhen(final Condition c) {
        return Collections.singletonList(Collections.singletonList(c));
    }
}
