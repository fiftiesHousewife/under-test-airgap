package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.tibco.RendezvousGate;
import net.bytebuddy.asm.Advice;

/** Copied into the start of TIBCO Rendezvous's {@code TibrvListener} constructors: a subject is being listened to. */
public final class RendezvousListenerAdvice {

    private RendezvousListenerAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Origin final Class<?> type, @Advice.AllArguments final Object[] arguments) {
        RendezvousGate.listen(type, arguments);
    }
}
