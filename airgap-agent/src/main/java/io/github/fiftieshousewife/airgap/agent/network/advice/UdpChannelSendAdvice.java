package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.UdpGate;
import java.net.SocketAddress;
import net.bytebuddy.asm.Advice;

/** Copied into the start of {@code DatagramChannel.send}. */
public final class UdpChannelSendAdvice {

    private UdpChannelSendAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(1) final SocketAddress address) {
        UdpGate.channel(address);
    }
}
