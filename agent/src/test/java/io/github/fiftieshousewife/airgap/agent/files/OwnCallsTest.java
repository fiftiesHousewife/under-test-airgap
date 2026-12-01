package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.RecordedCalls;
import org.junit.jupiter.api.Test;

// The class asking for a write or read is the first on the stack that is neither the JDK's nor a file gate's; the
// agent's own and the build tool's go ahead.
class OwnCallsTest {

    private static StackTraceElement frame(final String type) {
        return new StackTraceElement(type, "call", "File.java", 1);
    }

    @Test
    void findsTheClassAskingPastTheJdkAndTheGates() {
        final Decider decider = new RecordedCalls().decider("");
        assertAll(
                () -> assertThat(OwnCalls.writingClass(frame("java.io.FileOutputStream"), frame(FileGate.class
                        .getName()), frame(CopyGate.class.getName()), frame(ReadGate.class.getName()),
                        frame(SecureStreamGate.class.getName()), frame("sun.nio.fs.X"), frame("jdk.internal.Y"),
                        frame("javax.Z"), frame("com.sun.W"), frame("example.Orders"))).isEqualTo("example.Orders"),
                () -> assertThat(OwnCalls.writingClass(frame("java.io.FileOutputStream"))).isEmpty(),
                () -> assertThat(OwnCalls.isOwnCall(decider, frame("io.github.fiftieshousewife.airgap.agent.Baseline")))
                        .isTrue(),
                () -> assertThat(OwnCalls.isOwnCall(decider, frame("org.gradle.api.Task"))).isTrue(),
                () -> assertThat(OwnCalls.isOwnCall(decider, frame("example.Orders"))).isFalse());
    }
}
