package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.ServingThreads;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import net.bytebuddy.asm.Advice;

/**
 * Copied into a servlet container's {@code FilterChain.doFilter} and {@code HttpServlet.service}: the thread counts as
 * serving a request while either runs (see {@link ServingThreads}), and the request's id and what it throws are kept
 * (see {@link ServedRequests}).
 */
public final class RequestServedAdvice {

    private RequestServedAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final Object request) {
        ServingThreads.entered();
        ServedRequests.entered(request);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Thrown final Throwable thrown) {
        ServedRequests.left(thrown);
        ServingThreads.left();
    }
}
