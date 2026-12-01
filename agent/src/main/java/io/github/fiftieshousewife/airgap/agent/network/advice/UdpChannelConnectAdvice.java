package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.UdpGate;
import java.net.SocketAddress;
import net.bytebuddy.asm.Advice;

/** Copied into the start of a datagram channel's connect. */
public final class UdpChannelConnectAdvice {

    private UdpChannelConnectAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final SocketAddress address) {
        UdpGate.channel(address);
    }
}
