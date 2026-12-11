package io.github.fiftieshousewife.airgap.agent.network;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import java.net.SocketAddress;

/** Where the SCTP send hook sends its calls. Loaded by the bootstrap class loader, like {@link Gate}. */
public final class SctpGate {

    private static final OwnWork OWN_WORK = Gate.ownWork();

    private SctpGate() {
    }

    /**
     * An SCTP message is being sent, which may make an association with the address it names.
     *
     * @param messageInfo the message's {@code MessageInfo}
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    public static void sctpSend(final Object messageInfo) {
        Gate.stopIfProbing(Kind.TCP);
        if (messageInfo == null || Gate.isDeciding()) {
            return;
        }
        final Object address;
        OWN_WORK.starts();
        try {
            address = messageInfo.getClass().getMethod("address").invoke(messageInfo);
        } catch (ReflectiveOperationException | RuntimeException notAMessage) {
            return;
        } finally {
            OWN_WORK.ends();
        }
        if (address instanceof SocketAddress) {
            NetworkGate.tcp((SocketAddress) address);
        }
    }
}
