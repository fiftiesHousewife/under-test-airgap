package io.github.fiftieshousewife.airgap.agent.requests;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The exceptions each request the test bench's explorer sends meets, so the explorer can show why a request got
 * a server error. The request's id comes from its {@code X-Airgap-Request} header, read as the request enters the
 * servlet container. Each exception a framework turns into a response, or the container sees thrown, is one JSON line
 * in {@code <report>-requests.jsonl}, written as it is met, before the response is sent: at most 20 for a request,
 * each class and message once. Kept only in a start by the test bench, since a message may hold a value the
 * request sent. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class ServedRequests {

    public static final String ID_HEADER = "X-Airgap-Request";
    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final ThreadLocal<Served> SERVED = ThreadLocal.withInitial(Served::new);
    private static final List<Consumer<String>> ENDED = new CopyOnWriteArrayList<>();
    private static volatile File file;

    private ServedRequests() {
    }

    /**
     * Starts keeping exceptions, for a start by the test bench.
     *
     * @param report the agent's report, which the file goes beside
     * @param run the kind of JVM: exceptions are kept only for {@code test-bench}
     */
    public static void open(final Path report, final String run) {
        file = TestBenchFiles.beside(report, run, "requests");
    }

    /** @param request the {@code HttpServletRequest} entering a filter chain or a servlet's {@code service} */
    public static void entered(final Object request) {
        final Served served = SERVED.get();
        if (served.entered() && file != null) {
            served.identify(idSent(request));
        }
    }

    /** @return the id of the request this thread serves, which the explorer sent; null outside one */
    public static String currentRequest() {
        return file == null ? null : SERVED.get().getId();
    }

    /** @param listener given the id of each request the explorer sent, on its thread, as it ends */
    public static void whenEnded(final Consumer<String> listener) {
        ENDED.add(listener);
    }

    /** @param thrown what a filter chain or a servlet's {@code service} threw as it ended; null if it returned */
    public static void left(final Throwable thrown) {
        if (thrown != null) {
            record(thrown);
        }
        final String id = SERVED.get().getId();
        if (SERVED.get().left() && id != null) {
            ENDED.forEach(listener -> told(listener, id));
        }
    }

    // Nothing the agent does may fail the application: a listener that fails, a class it can't link included, loses
    // this request only, and the request and the other listeners go on. The JVM's own failures, such as running out
    // of memory, still go to the application
    @SuppressWarnings("PMD.AvoidCatchingThrowable")
    private static void told(final Consumer<String> listener, final String id) {
        try {
            listener.accept(id);
        } catch (VirtualMachineError failing) {
            throw failing;
        } catch (Throwable failed) {
            // Left out: see above.
        }
    }

    /** @param arguments a framework's exception handler's arguments, one of them the exception it handles */
    public static void caught(final Object... arguments) {
        for (final Object argument : arguments) {
            if (argument instanceof Throwable) {
                record((Throwable) argument);
                return;
            }
        }
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    private static void record(final Throwable thrown) {
        final File into = file;
        final Served served = SERVED.get();
        if (into == null || Gate.isDeciding()) {
            return;
        }
        OWN_WORK.starts();
        try {
            if (served.keeps(thrown)) {
                TestBenchFiles.append(into, ThrownLines.line(served.getId(), thrown));
            }
        } catch (IOException | RuntimeException unwritable) {
            // An exception the agent can't keep, or whose own message throws, is left out: the explorer still has the
            // response's status, and the application's handler goes on as if the agent weren't there.
        } finally {
            OWN_WORK.ends();
        }
    }

    // The header's value, read through the request's public getHeader; null if it has none or can't be read
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    private static String idSent(final Object request) {
        try {
            final Object id = request.getClass().getMethod("getHeader", String.class).invoke(request, ID_HEADER);
            return id == null ? null : String.valueOf(id);
        } catch (ReflectiveOperationException | RuntimeException unreadable) {
            return null;
        }
    }
}
