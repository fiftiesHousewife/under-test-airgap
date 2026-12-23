package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.InAppSolver;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.JvmState;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphSolveTest {

    @Test
    @DisplayName("A condition on the JVM's locale alone is judged with the application's settings")
    void judgesAConditionOnTheLocaleWithTheApplicationsSettings() throws IOException, URISyntaxException,
            SQLException {
        try (InAppSolver classes = InAppSolver.loaded(classes(), GraphSolveTest.class.getClassLoader())) {
            final GraphSolve solve = classes.solve(HandlerCall.builder()
                    .app(GraphSolveTest.class.getClassLoader())
                    .owner("io/github/fiftieshousewife/airgap/testbench/explore/graph/GraphSolveTest$Noting")
                    .method("create")
                    .descriptor("(Ljava/lang/String;)V")
                    .build());
            solve.judgeWith(new JvmState(Collections.singletonMap("locale", "fr-FR"), Collections.emptyMap(),
                    Collections.emptySet()));
            assertThat(solve.judge(Collections.emptyMap()).holds(new Condition("==", language(), new Const("fr")),
                    Rounds.NONE)).isEqualTo(Boolean.TRUE);
        }
    }

    private static Term language() {
        return CallTo.builder()
                .owner("java/util/Locale")
                .name("getLanguage")
                .descriptor("()Ljava/lang/String;")
                .receiver(CallTo.builder()
                        .owner("java/util/Locale")
                        .name("getDefault")
                        .descriptor("()Ljava/util/Locale;")
                        .arguments(Collections.emptyList())
                        .build())
                .arguments(Collections.emptyList())
                .build();
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static String classes() throws URISyntaxException {
        return new File(Noting.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getAbsolutePath();
    }

    static final class Noting {

        private final List<String> notes = new ArrayList<>();

        void create(final String note) {
            notes.add(note);
        }
    }
}
