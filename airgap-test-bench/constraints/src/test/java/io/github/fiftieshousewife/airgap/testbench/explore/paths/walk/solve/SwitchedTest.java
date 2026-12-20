package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Json;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class SwitchedTest {

    @Test
    @DisplayName("Each condition on the way to a case of a switch on an enum the body chooses has a value")
    @SuppressWarnings("unchecked")
    void evaluatesEachConditionOfASwitchOnAnEnum() {
        final String owner = Type.getInternalName(Ruled.class);
        final Solve solve = new Solve(new InAppSolver(WalkFixtures.walker()), HandlerCall.builder()
                .app(SwitchedTest.class.getClassLoader())
                .self(new Ruled())
                .realArgs(Collections.singletonMap(1, "{}"))
                .build(), Sessions.DISCARDED);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(owner, "create", InAppSolves.TEXT_HANDLER);
        solve.body = (Map<String, Object>) Json.parse("{\"accountingRule\":2,\"fundMappings\":[{\"reasonId\":1}]}");
        final List<PathTo> paths = solve.walker.paths(owner, "create", InAppSolves.TEXT_HANDLER);
        final String values = paths.stream()
                .filter(p -> p.getSite().toString().contains("account.not.found"))
                .flatMap(p -> p.getConditions().stream())
                .map(c -> c + "  =>  " + solve.evaluating.judged(c))
                .collect(Collectors.joining("\n"));
        assertThat(values).doesNotContain("=>  ?").contains("body[fundMappings]", "(0 iadd 1) < ");
    }
}
