package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.routes.RegisteredRoutes;
import net.bytebuddy.asm.Advice;

/**
 * Copied into Struts 2's and WebWork's {@code DefaultConfiguration.rebuildRuntimeConfiguration}: once it returns, the
 * configuration's actions are complete, and their routes are kept for the local-start loop's explorer (see
 * {@link RegisteredRoutes}).
 */
public final class StrutsRoutesAdvice {

    private StrutsRoutesAdvice() {
    }

    @Advice.OnMethodExit
    static void exit(@Advice.This final Object configuration) {
        RegisteredRoutes.struts(configuration);
    }
}
