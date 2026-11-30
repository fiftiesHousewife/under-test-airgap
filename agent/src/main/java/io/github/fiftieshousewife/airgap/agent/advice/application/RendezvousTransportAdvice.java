package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.tibco.RendezvousGate;
import net.bytebuddy.asm.Advice;

/** Copied into the start of TIBCO Rendezvous's {@code TibrvRvdTransport} constructors: a transport is being made. */
public final class RendezvousTransportAdvice {

    private RendezvousTransportAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Origin final Class<?> type, @Advice.AllArguments final Object[] arguments) {
        RendezvousGate.transport(type, arguments);
    }
}
