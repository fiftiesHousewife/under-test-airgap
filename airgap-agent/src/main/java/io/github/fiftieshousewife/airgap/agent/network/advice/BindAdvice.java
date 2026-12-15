package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.addresses.OwnPorts;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the end of every server socket's and UDP socket's bind, once it has succeeded: the port it's bound to is
 * this JVM's own, so connections to it on the machine itself stay inside the JVM.
 */
public final class BindAdvice {

    private BindAdvice() {
    }

    @Advice.OnMethodExit
    static void exit(@Advice.This final Object bound) {
        OwnPorts.noteBound(bound);
    }
}
