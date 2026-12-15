package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.UdpGate;
import java.net.InetAddress;
import net.bytebuddy.asm.Advice;

/** Copied into {@code DatagramSocket.connect(InetAddress, int)}. */
public final class UdpAddressAdvice {

    private UdpAddressAdvice() {
    }

    @Advice.OnMethodEnter
    static boolean enter(@Advice.Argument(0) final InetAddress address, @Advice.Argument(1) final int port) {
        return UdpGate.socket(address, port);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final boolean decidedBefore) {
        UdpGate.socketDone(decidedBefore);
    }
}
