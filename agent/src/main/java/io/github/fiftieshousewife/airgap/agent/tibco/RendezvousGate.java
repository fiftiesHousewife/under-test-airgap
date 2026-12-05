package io.github.fiftieshousewife.airgap.agent.tibco;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.Target;

/**
 * Where the hooks in TIBCO Rendezvous's own classes send their calls. A Rendezvous program talks to the network through
 * a daemon, {@code rvd}, usually on the machine itself, so the network hooks see only a connection to loopback, which
 * is always allowed: the daemon then sends the program's messages to every machine on the network. So the agent hooks
 * Rendezvous itself: a transport being made is decided like any risky call, by its service, and refused as a machine
 * with no daemon would refuse it, with {@code TibrvException} and the status {@code DAEMON_NOT_FOUND}; each message
 * sent, and each listener made, is decided and reported with its subject. Loaded by the bootstrap class loader, like
 * {@link Gate}, and reads Rendezvous's classes by reflection, so the agent needs none of them.
 */
public final class RendezvousGate {

    private static final String RVD_TRANSPORT = "com.tibco.tibrv.TibrvRvdTransport";

    private RendezvousGate() {
    }

    /**
     * A {@code TibrvRvdTransport} is being made, with its service, network and daemon, or none for the defaults.
     *
     * @param type the transport's class, whose class loader can see {@code TibrvException}
     * @param arguments the constructor's arguments
     */
    public static void transport(final Class<?> type, final Object... arguments) {
        if (!RendezvousTargets.madeByAnotherConstructor(RVD_TRANSPORT)) {
            check(type, RendezvousTargets.ofTransport(RendezvousTargets.text(arguments, 0),
                    RendezvousTargets.text(arguments, 1), RendezvousTargets.text(arguments, 2)));
        }
    }

    /**
     * A message is being sent on a transport.
     *
     * @param transport the {@code TibrvTransport} sending it, read by reflection for its service
     * @param message the {@code TibrvMsg}
     */
    public static void send(final Object transport, final Object message) {
        check(transport.getClass(), RendezvousTargets.ofSubject(transport, "send",
                RendezvousTargets.read(message, "getSendSubject")));
    }

    /**
     * A listener is being made: its arguments include the transport it listens on and the subject it listens to.
     *
     * @param type the listener's class
     * @param arguments the constructor's arguments
     */
    public static void listen(final Class<?> type, final Object... arguments) {
        check(type, RendezvousTargets.ofSubject(RendezvousTargets.transportIn(arguments), "listen",
                RendezvousTargets.subjectIn(arguments)));
    }

    private static void check(final Class<?> type, final Target target) {
        final Throwable refusal = Gate.refusal(Kind.TIBCO_RV, target);
        if (refusal != null) {
            RendezvousGate.<RuntimeException>sneakyThrow(RendezvousRefusals.of(type, refusal));
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void sneakyThrow(final Throwable thrown) throws T {
        throw (T) thrown;
    }
}
