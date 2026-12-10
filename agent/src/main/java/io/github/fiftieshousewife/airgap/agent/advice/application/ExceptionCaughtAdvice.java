package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import net.bytebuddy.asm.Advice;

/**
 * Copied into a framework's exception handler, such as a JAX-RS {@code ExceptionMapper.toResponse} or Spring MVC's
 * {@code DispatcherServlet.processHandlerException}: the exception it turns into a response is kept for the request
 * (see {@link ServedRequests}).
 */
public final class ExceptionCaughtAdvice {

    private ExceptionCaughtAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.AllArguments final Object[] arguments) {
        ServedRequests.caught(arguments);
    }
}
