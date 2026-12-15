package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.UdpGate;
import java.net.DatagramPacket;
import net.bytebuddy.asm.Advice;

/** Copied into {@code DatagramSocket.send}, and {@code MulticastSocket.send} with a time-to-live. */
public final class UdpPacketAdvice {

    private UdpPacketAdvice() {
    }

    @Advice.OnMethodEnter
    static boolean enter(@Advice.Argument(0) final DatagramPacket packet) {
        return UdpGate.socket(packet);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final boolean decidedBefore) {
        UdpGate.socketDone(decidedBefore);
    }
}
