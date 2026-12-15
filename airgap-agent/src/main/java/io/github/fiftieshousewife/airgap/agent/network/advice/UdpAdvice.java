package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.UdpGate;
import java.net.SocketAddress;
import net.bytebuddy.asm.Advice;

/** Copied into {@code DatagramSocket.connect(SocketAddress)}. */
public final class UdpAdvice {

    private UdpAdvice() {
    }

    @Advice.OnMethodEnter
    static boolean enter(@Advice.Argument(0) final SocketAddress address) {
        return UdpGate.socket(address);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final boolean decidedBefore) {
        UdpGate.socketDone(decidedBefore);
    }
}
