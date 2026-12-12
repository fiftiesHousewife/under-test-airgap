package io.github.fiftieshousewife.airgap.agent.requests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// An exception's line keeps the frames of its deepest cause outside the JDK, innermost first and at most eight, so a
// reader can find the method that made the check a shared helper threw for
class ThrownLinesTest {

    @Test
    void keepsTheDeepestCausesFramesOutsideTheJdkInnermostFirst() {
        final IllegalArgumentException cause = new IllegalArgumentException("not a valid account");
        cause.setStackTrace(new StackTraceElement[] {
            new StackTraceElement("java.lang.Integer", "parseInt", "Integer.java", 600),
            new StackTraceElement("org.example.Validation", "fail", "Validation.java", 94),
            new StackTraceElement("org.example.Assembler", "account", "Assembler.java", 106),
            new StackTraceElement("jdk.internal.reflect.Method", "invoke", "Method.java", 1),
            new StackTraceElement("org.example.Resource", "create", "Resource.java", 40)});

        assertThat(ThrownLines.line("9", new IllegalStateException("failed", cause))).contains("\"frames\":["
                + "\"org.example.Validation.fail:94\",\"org.example.Assembler.account:106\","
                + "\"org.example.Resource.create:40\"]");
    }
}
