package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mappings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class SwitchedTest {

    @Test
    @DisplayName("Each condition on the way to a check of each item of a list built from the body's array has a value")
    void evaluatesEachConditionOfAListBuiltFromTheBody() {
        assertThat(values(new Mappings(new Mappings.Helper(ignoredId -> null)), "reason.invalid",
                        "{\"reasonMappings\":[{\"reasonId\":1,\"accountId\":2}]}"))
                .doesNotContain("=>  ?")
                .startsWith("FIRES: ");
    }

    @Test
    @DisplayName("Each condition on the way to a case of a switch on an enum the body chooses has a value")
    void evaluatesEachConditionOfASwitchOnAnEnum() {
        assertThat(values(new Ruled(), "account.not.found",
                        "{\"accountingRule\":2,\"fundMappings\":[{\"reasonId\":1}]}"))
                .doesNotContain("=>  ?")
                .contains("body[fundMappings]", "(0 iadd 1) < ");
    }

    @SuppressWarnings("unchecked")
    private static String values(final Object handler, final String code, final String body) {
        final String owner = Type.getInternalName(handler.getClass());
        final Solve solve = new Solve(new InAppSolver(WalkFixtures.walker()), HandlerCall.builder()
                .app(SwitchedTest.class.getClassLoader())
                .self(handler)
                .realArgs(Collections.singletonMap(1, "{}"))
                .build(), Sessions.DISCARDED);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(owner, "create", InAppSolves.TEXT_HANDLER);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(body);
        final List<PathTo> paths = solve.walker.paths(owner, "create", InAppSolves.TEXT_HANDLER);
        return paths.stream()
                .filter(p -> p.getSite().toString().contains(code))
                .map(new Explaining(solve)::values)
                .collect(Collectors.joining("\n"));
    }
}
