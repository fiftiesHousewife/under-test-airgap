package io.github.fiftieshousewife.airgap.agent.requests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// An exception's line keeps the frames of its deepest cause outside the JDK, innermost first and at most 32, so a
// reader can find the method that made the check a shared helper threw for, and the application's method that called
// a service past a framework's proxies and interceptors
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

    @Test
    void keepsTheCallerPastAFrameworksInterceptors() {
        final StackTraceElement[] frames = new StackTraceElement[12];
        frames[0] = new StackTraceElement("org.example.Service", "validate", "Service.java", 133);
        for (int at = 1; at < frames.length - 1; at++) {
            frames[at] = new StackTraceElement("org.example.framework.Interceptor", "invoke", "Interceptor.java", at);
        }
        frames[frames.length - 1] = new StackTraceElement("org.example.Resource", "validate", "Resource.java", 103);
        final IllegalStateException thrown = new IllegalStateException("token invalid");
        thrown.setStackTrace(frames);

        assertThat(ThrownLines.line("9", thrown)).contains("\"org.example.Resource.validate:103\"]");
    }
}
