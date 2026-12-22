package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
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

    @Test
    @DisplayName("A merge kept holds its conditions while the merges around it lose theirs")
    void keepsTheConditionsOfTheMergesKept() {
        final List<List<List<Condition>>> when = Arrays.asList(
                Collections.singletonList(Collections.singletonList(new Condition("==", FIRST, new Const(0L)))),
                Collections.singletonList(Collections.singletonList(new Condition("!=", FIRST, new Const(0L)))));
        final Merge status = new Merge(Arrays.asList(new Const(100L), new Const(300L)), when);
        final Merge outer = new Merge(Arrays.asList(status, SECOND), when);
        final Term kept = Branches.withoutBranches(outer, m -> m == status, 0);
        assertAll(
                () -> assertThat(((Merge) kept).getWhen()).isNull(),
                () -> assertThat(((Merge) kept).getValues().get(0)).isSameAs(status),
                () -> assertThat(((Merge) Branches.withoutBranches(outer, ignored -> false, 0)).getValues().get(0))
                        .isEqualTo(new Merge(status.getValues())));
    }
}
