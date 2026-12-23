package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Tagged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotTakenTest {

    @Test
    @DisplayName("A field whose presence alone is rejected isn't taken; one a library reads from the text is")
    void takesAFieldALibraryReadsButNotOneWhosePresenceIsRejected() {
        assertAll(
                () -> assertTrue(isNotTaken(new Tagged(), "{}", "legacyCode")),
                () -> assertFalse(isNotTaken(new Tagged(), "{}", "ref")));
    }

    // Whether the handler's create doesn't take the field beside the body given, as the explorer asks once it succeeded
    @SuppressWarnings("unchecked")
    private static boolean isNotTaken(final Object handler, final String start, final String field)
            throws IOException {
        final MethodRef ref = new Asked(handler, "create", start).ref();
        final GraphSolve graph = new InAppSolver(WalkFixtures.walker()).solve(HandlerCall.builder()
                .app(NotTakenTest.class.getClassLoader())
                .self(handler)
                .owner(ref.getOwner())
                .method(ref.getName())
                .descriptor(ref.getDesc())
                .build());
        return graph.isNotTaken((Map<String, Object>) JsonText.parseKeepingWholeNumbers(start), field);
    }
}
