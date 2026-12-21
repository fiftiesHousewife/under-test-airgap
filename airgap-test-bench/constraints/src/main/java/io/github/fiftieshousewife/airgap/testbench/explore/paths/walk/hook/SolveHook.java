package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.Type;

/**
 * Called first in a hooked handler. A body holding the solve marker runs the solver, loaded from its own class path,
 * with the handler's object and the request's arguments, on a thread the airgap agent lets only read the database;
 * any other body runs the handler, as ever. {@link #MARKER} is the
 * member of a request's body that asks for a solve.
 */
public final class SolveHook {

    public static final String MARKER = "\"__airgapSolve\"";

    private SolveHook() {
    }

    /**
     * @param self the handler's object
     * @param args the request's arguments, in the handler's order
     * @param handler the handler as "owner name descriptor"
     * @return the solve's answer, or null to run the handler
     */
    @SuppressFBWarnings(value = "USO_UNSAFE_STATIC_METHOD_SYNCHRONIZATION",
            justification = "One solve at a time, as the requests the test bench sends come one at a time")
    public static synchronized Object enter(final Object self, final Object[] args, final String handler) {
        if (Arrays.stream(args).noneMatch(a -> a instanceof String && ((String) a).contains(MARKER))) {
            return null;
        }
        return respond(self, handler.split(" ")[2], answer(self, args, handler));
    }

    // The body solved and the solve's report, or what it threw
    @SuppressFBWarnings(value = "INFORMATION_EXPOSURE_THROUGH_AN_ERROR_MESSAGE",
            justification = "The answer goes back to the test bench that asked, as the solve's report")
    private static String answer(final Object self, final Object[] args, final String handler) {
        final ByteArrayOutputStream report = new ByteArrayOutputStream();
        try {
            final Map<String, Object> request = request(self, args, handler);
            request.put("out", new PrintStream(report, true, "UTF-8"));
            final Object solved = ReadOnlyMark.reading(() -> SolverLoader.solver(
                    SolveAgent.SETTINGS.getProperty("solverClasspath")).apply(request));
            return String.format(Locale.ROOT, "{\"body\":%s,\"report\":%s}", solved, quoted(text(report)));
        } catch (Throwable t) {
            final StringWriter w = new StringWriter();
            t.printStackTrace(new PrintWriter(w));
            return String.format(Locale.ROOT, "{\"error\":%s,\"report\":%s}", quoted(w.toString()),
                    quoted(text(report)));
        }
    }

    private static String text(final ByteArrayOutputStream report) {
        return new String(report.toByteArray(), StandardCharsets.UTF_8);
    }

    // What the solver is given: the application's classes, the handler's object and arguments, and what to solve
    private static Map<String, Object> request(final Object self, final Object[] args, final String handler) {
        final Properties s = SolveAgent.SETTINGS;
        final String[] h = handler.split(" ");
        final Map<String, Object> request = new HashMap<>();
        request.put("dirsText", s.getProperty("dirsText"));
        request.put("app", self.getClass().getClassLoader());
        request.put("self", self);
        request.put("realArgs", slots(h[2], args));
        request.put("db", markerValue(args, "db"));
        request.put("run", new String[] {s.getProperty("dirs"), s.getProperty("doc"), markerValue(args, "endpoint"),
            h[0], h[1], h[2], "{}", ""});
        return request;
    }

    // A setting the request's solve marker holds, as "__airgapSolve": {"db": "jdbc:..."}
    static String markerValue(final Object[] args, final String key) {
        for (final Object a : args) {
            if (!(a instanceof String) || !((String) a).contains(MARKER)) {
                continue;
            }
            final Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher((String) a);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }

    // A handler that gives text gives the solve's answer; any other ends the request with a JAX-RS response that
    // holds it, made from the application's own JAX-RS classes
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_RUNTIMEEXCEPTION",
            justification = "Throws the framework's own exception for a response, which the framework sends")
    static Object respond(final Object self, final String desc, final String json) {
        if (desc.endsWith(")Ljava/lang/String;")) {
            return json;
        }
        try {
            final ClassLoader app = self.getClass().getClassLoader();
            final Class<?> response = Class.forName("jakarta.ws.rs.core.Response", true, app);
            final Object builder = response.getMethod("ok", Object.class, String.class)
                    .invoke(null, json, "application/json");
            final Object built = builder.getClass().getMethod("build").invoke(builder);
            final Class<?> failure = Class.forName("jakarta.ws.rs.WebApplicationException", true, app);
            throw (RuntimeException) failure.getConstructor(response).newInstance(built);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // The request's arguments by the slot each takes in the handler's frame
    static Map<Integer, Object> slots(final String desc, final Object[] args) {
        final Map<Integer, Object> out = new HashMap<>();
        final Type[] types = Type.getArgumentTypes(desc);
        int slot = 1;
        for (int k = 0; k < args.length; k++) {
            out.put(slot, args[k]);
            slot += types[k].getSize();
        }
        return out;
    }

    static String quoted(final String text) {
        final StringBuilder b = new StringBuilder("\"");
        for (final char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < 0x20) {
                b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
