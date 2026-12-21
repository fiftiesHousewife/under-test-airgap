package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PathFieldsTest {

    @Test
    @DisplayName("A path names a field its error code holds as a whole word, or its arguments hold as text")
    void namesAFieldOnlyAsAWholeWord() {
        final PathTo p = new PathTo(Collections.emptyList(), Site.builder()
                .where("A.check:1")
                .kind("new IllegalArgumentException")
                .code(new Const("validation.msg.loan.amount.invalid"))
                .arguments(Collections.singletonList(new Const("principal")))
                .build());
        assertAll(
                () -> assertThat(PathFields.namesField(p, "amount")).isTrue(),
                () -> assertThat(PathFields.namesField(p, "principal")).isTrue(),
                () -> assertThat(PathFields.namesField(p, "id")).isFalse(),
                () -> assertThat(PathFields.namesField(p, "loanId")).isFalse());
    }
}
