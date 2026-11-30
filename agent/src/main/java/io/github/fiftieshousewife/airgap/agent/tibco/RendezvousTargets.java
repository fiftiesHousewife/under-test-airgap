package io.github.fiftieshousewife.airgap.agent.tibco;

import io.github.fiftieshousewife.airgap.agent.Target;

// What a Rendezvous call reaches, read from Rendezvous's own objects by reflection: a transport by its service (7500
// by default), network and daemon (tcp:7500, on the machine itself, by default), shown as
// "tibrv:7500 network=;239.1.1.1 daemon=tcp:7500"; a send or a listener by its transport's service and its subject,
// shown as "tibrv:7500 send ORDERS.NEW". A certified transport's service is its Rendezvous transport's.
final class RendezvousTargets {

    static final String DEFAULT_SERVICE = "7500";
    private static final String DEFAULT_DAEMON = "tcp:7500";
    private static final String UNKNOWN = "(unknown)";

    private RendezvousTargets() {
    }

    static Target ofTransport(final String service, final String network, final String daemon) {
        final String named = service == null || service.isEmpty() ? DEFAULT_SERVICE : service;
        final String detail = "network=" + orEmpty(network) + " daemon="
                + (daemon == null || daemon.isEmpty() ? DEFAULT_DAEMON : daemon);
        return Target.ofRendezvous(named, "tibrv:" + named + " " + detail, detail);
    }

    // verb: send or listen
    static Target ofSubject(final Object transport, final String verb, final String subject) {
        final String service = serviceOf(transport);
        return Target.ofRendezvous(service, "tibrv:" + service + " " + verb + " " + orUnknown(subject), null);
    }

    // Returns the argument at the index if it's text, or null
    static String text(final Object[] arguments, final int index) {
        return arguments.length > index && arguments[index] instanceof String ? (String) arguments[index] : null;
    }

    // Returns the first argument that is a Rendezvous transport, or null
    static Object transportIn(final Object... arguments) {
        for (final Object argument : arguments) {
            if (argument != null && hasMethod(argument, "getService", "getTransport")) {
                return argument;
            }
        }
        return null;
    }

    // Returns the first text argument, the subject a listener listens to, or null
    static String subjectIn(final Object... arguments) {
        for (final Object argument : arguments) {
            if (argument instanceof String) {
                return (String) argument;
            }
        }
        return null;
    }

    // Whether the constructor being entered was called by another of its class's constructors, already decided.
    static boolean madeByAnotherConstructor(final String className) {
        int constructors = 0;
        for (final StackTraceElement frame : new Throwable().getStackTrace()) {
            if (className.equals(frame.getClassName()) && "<init>".equals(frame.getMethodName())) {
                constructors++;
            }
        }
        return constructors > 1;
    }

    // Returns what a method without arguments answers, as text, or null if it has none or fails
    static String read(final Object target, final String method) {
        final Object value = call(target, method);
        return value == null ? null : String.valueOf(value);
    }

    private static String serviceOf(final Object transport) {
        final String service = read(transport, "getService");
        if (service != null) {
            return service.isEmpty() ? DEFAULT_SERVICE : service;
        }
        final String wrapped = read(call(transport, "getTransport"), "getService");
        return wrapped == null ? UNKNOWN : wrapped;
    }

    private static boolean hasMethod(final Object target, final String... names) {
        for (final String name : names) {
            try {
                target.getClass().getMethod(name);
                return true;
            } catch (NoSuchMethodException absent) {
                // Not this one; try the next.
            }
        }
        return false;
    }

    private static Object call(final Object target, final String method) {
        if (target == null) {
            return null;
        }
        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (ReflectiveOperationException | SecurityException unreadable) {
            return null;
        }
    }

    private static String orEmpty(final String text) {
        return text == null ? "" : text;
    }

    private static String orUnknown(final String text) {
        return text == null ? UNKNOWN : text;
    }
}
