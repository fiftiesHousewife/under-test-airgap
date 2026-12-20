package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.BodySlots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Examples;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Json;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.UniqueValues;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Outcomes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflecting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.objectweb.asm.tree.MethodNode;

// The spike's solver, translated: the body an endpoint's rules allow, chosen before any request. Starts from the API
// document's example, judges every path to a site on it, and repairs each path that would fail, until none fails or
// none can be repaired
final class Solve {

    static final Object UNKNOWN = Outcomes.UNKNOWN;
    static final Object THROWS = Outcomes.THROWS;
    final List<String> log = new ArrayList<>();
    final ClassLoader app;
    final PrintStream out;
    final Object self;
    final Map<Integer, Object> realArgs;
    final Walker walker;
    final Judging judging;
    final Calling calling;
    final Solving solving;
    final DbRows rows;
    final Reports reports = new Reports(this);
    final BodyEdits bodyEdits = new BodyEdits(this);
    final SameField sameField = new SameField(this);
    final Edits edits = new Edits(this);
    final Reflecting reflecting;
    final BodyVersions versions = new BodyVersions(this);
    final Evaluating evaluating = new Evaluating(this);
    final Merges merges = new Merges(this);
    Map<String, Object> body;
    Map<String, Object> exampleBody;
    int bodyAt = -1;
    String key;
    long deadline = Long.MAX_VALUE;
    MadeRows made = MadeRows.NONE;
    @SuppressFBWarnings(value = "UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR",
            justification = "Set by the solve before its first round")
    Map<String, List<PathTo>> byField;
    final InAppSolver lasting;
    private final HandlerCall call;

    Solve(final InAppSolver lasting, final HandlerCall call, final PrintStream out) {
        this.lasting = lasting;
        this.call = call;
        this.app = call.getApp();
        this.self = call.getSelf();
        this.realArgs = call.getRealArgs();
        this.out = out;
        this.walker = lasting.walker;
        this.rows = lasting.rows;
        this.judging = new Judging(this);
        this.calling = new Calling(this);
        this.reflecting = new Reflecting(app, walker, lasting.reflections);
        this.solving = new Solving(this);
    }

    String option(final String name) {
        final Object marker = realArgs.get(bodyAt) instanceof String
                ? ((Map<?, ?>) Json.parse((String) realArgs.get(bodyAt))).get("__airgapSolve") : null;
        final Object v = marker instanceof Map ? ((Map<?, ?>) marker).get(name) : null;
        return v == null ? null : String.valueOf(v);
    }

    // The request's constants are read from the handler, so its command's handler is the one a call dispatches to
    private int handled() {
        walker.handling(call.handler());
        return bodySlot(call.getOwner(), call.getMethod(), call.getDescriptor());
    }

    int bodySlot(final String owner, final String name, final String desc) {
        final MethodNode m = walker.method(owner, name, desc);
        return m == null ? -1 : BodySlots.of(m, desc);
    }

    // What the solver keeps from one solve to the next that a new row or a new term would make wrong
    void forgetEarlierSolves() {
        EachKeys.forget();
        rows.forgetIds();
    }

    @SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
            justification = "Reads the API document the solve request names; evaluating runs the application's own"
                    + " code, which may throw anything")
    String run() throws Exception {
        forgetEarlierSolves();
        bodyAt = handled();
        deadline = deadlineSet();
        final long began = System.nanoTime();
        final List<PathTo> all = option("paths") != null ? lasting.readPaths(Paths.get(option("paths")))
                : walker.paths(call.getOwner(), call.getMethod(), call.getDescriptor());
        out.printf(Locale.ROOT, "paths ready after %.1f s%n", (System.nanoTime() - began) / 1e9);
        final List<PathTo> paths = solvedFrom(all, Paths.get(call.getDocument()));
        final String solved = Json.write(withFreshUniqueValues());
        out.printf(Locale.ROOT, "solved after %.1f s%n", (System.nanoTime() - began) / 1e9);
        if (System.nanoTime() > deadline) {
            out.println("stopped at the time limit: what is undecided may be only for want of time");
        }
        reports.all(paths, all);
        out.printf(Locale.ROOT, "reported after %.1f s%n", (System.nanoTime() - began) / 1e9);
        deadline = Long.MAX_VALUE;
        forgetEarlierSolves();
        return solved;
    }

    private Map<String, Object> withFreshUniqueValues() {
        body = new UniqueValues(rows).freshFor(call.handler(), body, out);
        return body;
    }

    private long deadlineSet() {
        return option("seconds") == null ? Long.MAX_VALUE
                : System.nanoTime() + Long.parseLong(option("seconds")) * 1_000_000_000L;
    }

    // The paths left once the body, started from the API document's example, is solved
    private List<PathTo> solvedFrom(final List<PathTo> all, final Path document) throws IOException {
        body = Examples.example(Json.parse(new String(Files.readAllBytes(document), StandardCharsets.UTF_8)),
                call.getEndpoint());
        exampleBody = body;
        log.add("start: " + Json.write(body));
        if ("made".equals(option("rows"))) {
            return solving.solveWithRowsMade(all);
        }
        solving.solve(all);
        return all;
    }
}
