package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.routes.RegisteredRoutes;
import net.bytebuddy.asm.Advice;

/**
 * Copied into Struts 1's {@code ActionServlet.init()}: once it returns, every module's actions are complete, and their
 * routes are kept for the local-start loop's explorer (see {@link RegisteredRoutes}).
 */
public final class Struts1RoutesAdvice {

    private Struts1RoutesAdvice() {
    }

    @Advice.OnMethodExit
    static void exit(@Advice.This final Object servlet) {
        RegisteredRoutes.struts1(servlet);
    }
}
