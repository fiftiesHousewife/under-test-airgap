package io.github.fiftieshousewife.airgap.agent.tibco;

import java.lang.reflect.Constructor;

// What a refused Rendezvous call throws: TibrvException, as a machine with no Rendezvous daemon to reach gives, with
// the status DAEMON_NOT_FOUND, both read from the application's own Rendezvous classes. Where those can't be made, the
// agent's own refusal is thrown instead.
final class RendezvousRefusals {

    private static final String EXCEPTION = "com.tibco.tibrv.TibrvException";
    private static final String STATUS = "com.tibco.tibrv.TibrvStatus";

    private RendezvousRefusals() {
    }

    // type: a Rendezvous class, whose class loader can see TibrvException
    // refusal: the agent's own refusal, whose message the exception carries
    static Throwable of(final Class<?> type, final Throwable refusal) {
        final String message = refusal.getMessage() + " (as if no Rendezvous daemon could be reached)";
        try {
            final ClassLoader loader = type.getClassLoader();
            return made(Class.forName(EXCEPTION, false, loader), message, daemonNotFound(loader));
        } catch (ReflectiveOperationException | LinkageError | SecurityException unmade) {
            return refusal;
        }
    }

    private static Throwable made(final Class<?> exception, final String message, final Integer status)
            throws ReflectiveOperationException {
        if (status != null) {
            final Constructor<?> withStatus = constructor(exception, String.class, int.class);
            if (withStatus != null) {
                return (Throwable) withStatus.newInstance(message, status);
            }
        }
        return (Throwable) exception.getConstructor(String.class).newInstance(message);
    }

    private static Constructor<?> constructor(final Class<?> type, final Class<?>... parameters) {
        try {
            return type.getConstructor(parameters);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }

    private static Integer daemonNotFound(final ClassLoader loader) {
        try {
            return Class.forName(STATUS, false, loader).getField("DAEMON_NOT_FOUND").getInt(null);
        } catch (ReflectiveOperationException | LinkageError | SecurityException unknown) {
            return null;
        }
    }
}
