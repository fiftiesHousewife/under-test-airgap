package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BranchesTest {

    private static final Param FIRST = new Param(1);
    private static final Param SECOND = new Param(2);
    private static final List<Term> BOTH = Arrays.asList(FIRST, SECOND);

    @Test
    @DisplayName("Changing each term gives the same list where none changed, and a new one holding each change")
    void changesEachTermOnlyWhereOneChanged() {
        final List<Term> changed = Branches.each(BOTH, t -> t == SECOND ? FIRST : t);
        assertAll(
                () -> assertThat(Branches.each(BOTH, t -> t)).isSameAs(BOTH),
                () -> assertThat(changed).containsExactly(FIRST, FIRST),
                () -> assertThat(changed.get(0)).isSameAs(FIRST));
    }
}
