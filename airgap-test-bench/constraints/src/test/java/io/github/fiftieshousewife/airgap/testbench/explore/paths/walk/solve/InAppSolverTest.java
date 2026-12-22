package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InAppSolverTest {

    @Test
    @DisplayName("A solve is recorded to the file its request's settings hold, in whichever argument holds them")
    void readsTheRecordingFileFromTheArgumentHoldingTheSettings() {
        final Map<Integer, Object> args = new HashMap<>();
        args.put(1, "loans");
        args.put(2, "{\"__airgapSolve\": {\"jfr\": \"build/solve.jfr\"}}");
        assertAll(
                () -> assertThat(InAppSolver.recordingFile(args)).isEqualTo("build/solve.jfr"),
                () -> assertThat(InAppSolver.recordingFile(new HashMap<>())).isNull());
    }
}
