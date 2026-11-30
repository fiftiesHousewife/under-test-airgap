package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.tibco.RendezvousGate;
import net.bytebuddy.asm.Advice;

/** Copied into the start of TIBCO Rendezvous's transports' {@code send}, {@code sendReply} and {@code sendRequest}. */
public final class RendezvousSendAdvice {

    private RendezvousSendAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object transport, @Advice.Argument(0) final Object message) {
        RendezvousGate.send(transport, message);
    }
}
