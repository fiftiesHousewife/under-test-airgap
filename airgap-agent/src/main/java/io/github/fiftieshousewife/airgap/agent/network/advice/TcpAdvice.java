package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.NetworkGate;
import java.net.SocketAddress;
import net.bytebuddy.asm.Advice;

/** Copied into the start of every blocking TCP connect: sockets and socket channels. */
public final class TcpAdvice {

    private TcpAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final SocketAddress address) {
        NetworkGate.tcp(address);
    }
}
