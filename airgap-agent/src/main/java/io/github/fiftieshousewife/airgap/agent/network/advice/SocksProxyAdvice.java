package io.github.fiftieshousewife.airgap.agent.network.advice;

import io.github.fiftieshousewife.airgap.agent.network.NetworkGate;
import net.bytebuddy.asm.Advice;

/** Copied into the start of the SOCKS socket's connection to its proxy, given by host and port. */
public final class SocksProxyAdvice {

    private SocksProxyAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final String host, @Advice.Argument(1) final int port) {
        NetworkGate.socksProxy(host, port);
    }
}
