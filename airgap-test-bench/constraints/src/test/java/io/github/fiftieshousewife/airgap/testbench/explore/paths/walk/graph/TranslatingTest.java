package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Limits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class TranslatingTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Handler.class), "create", "(II)V");

    @Test
    @DisplayName("A term put into the caller's terms keeps its merges' conditions past path reading's size limit")
    void keepsAMergesConditionsPastTheSizeLimit() {
        final Term text = new FieldRead("text", new FieldRead("command", new FieldRead("context", new Param(2))));
        final Term inCaller = new Translating(WalkFixtures.limited(Limits.of("termSize=3")), CREATE)
                .termInCaller(CREATE, Collections.singletonMap(1, text), parsed());
        assertThat(inCaller).isInstanceOfSatisfying(Merge.class, m -> assertThat(m.getWhen()).isNotNull());
    }

    private static Term parsed() {
        final Param text = new Param(1);
        final List<List<List<Condition>>> when = Arrays.asList(
                wholly(new Condition("==", text, new Const(""))),
                wholly(new Condition("!=", text, new Const(""))));
        return new Merge(Arrays.asList(new Const(null), new FieldRead("parsed", text)), when);
    }

    private static List<List<Condition>> wholly(final Condition c) {
        return Collections.singletonList(Collections.singletonList(c));
    }
}
