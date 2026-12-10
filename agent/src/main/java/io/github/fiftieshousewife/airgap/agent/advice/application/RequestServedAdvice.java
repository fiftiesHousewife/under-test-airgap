package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.ServingThreads;
import net.bytebuddy.asm.Advice;

/**
 * Copied into a servlet container's {@code FilterChain.doFilter} and {@code HttpServlet.service}: the thread counts as
 * serving a request while either runs (see {@link ServingThreads}).
 */
public final class RequestServedAdvice {

    private RequestServedAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter() {
        ServingThreads.entered();
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit() {
        ServingThreads.left();
    }
}
