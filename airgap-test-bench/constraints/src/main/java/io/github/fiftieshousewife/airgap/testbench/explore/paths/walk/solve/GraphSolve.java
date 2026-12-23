package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.Comparison;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.RecordedSides;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Exits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.BodyChoice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Makers;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.QueriedRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RecordedQuery;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RowsNeeded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.JvmState;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The solver outside the application, for a create sent to it over HTTP: the handler's graph, and a judge of its
 * conditions on a body, computed with the application's classes and JVM settings. A condition reading the handler's
 * own state is left undecided, as only the request decides it.
 */
public final class GraphSolve {

    private final InAppSolver lasting;
    private final Solve solve;
    private final HandlerGraph graph;
    private final Map<Integer, String> paths;
    private JvmState jvm = JvmState.unknown();

    // The paths are the handler's slots a path's variables are bound to, by the variables' names (see PathSlots)
    GraphSolve(final InAppSolver lasting, final Solve solve, final Map<Integer, String> paths) {
        this.lasting = lasting;
        this.solve = solve;
        this.graph = lasting.walker.graph(solve.call.handler());
        this.paths = paths;
    }

    /** @param database a connection to the stand-in database, the rows a condition reads, closed with the solve */
    public void readRowsFrom(final Connection database) {
        lasting.rows.use(database);
    }

    /** @param settings the application's JVM settings, which conditions on its locale and properties are judged with */
    public void judgeWith(final JvmState settings) {
        jvm = settings;
    }

    /** @param example the body edits start from, whose values an edit puts back */
    public void startFrom(final Map<String, Object> example) {
        solve.body = example;
        solve.exampleBody = example;
    }

    /** @return a run over the handler's graph, judging each condition on the body given, each list's items counted */
    public GraphRun.GraphRunBuilder run(final Map<String, Object> body) {
        return GraphRun.builder()
                .graph(graph)
                .exits(Exits.of(graph, lasting.walker.outcomes()::catches))
                .catches(lasting.walker.outcomes()::catches)
                .inCaller(new Translating(lasting.walker, solve.call.handler()))
                .judge(judge(body));
    }

    /** @return a body for each route to the handler's return, chosen from the start given, at most the most given */
    public List<Choice> chosen(final Map<String, Object> start, final int most) {
        return BodyChoice.builder()
                .runs(judge -> run(start).judge(judge).build())
                .judging(this::judge)
                .edits(solve.edits::toHold)
                .mostRoutes(most)
                .build()
                .chosen(start);
    }

    /**
     * @return whether the field, sent beside a body that has a route to the handler's return with a value left
     *     undecided, leaves it none: its presence alone is rejected, whatever its value, so the code doesn't take it
     */
    public boolean isNotTaken(final Map<String, Object> body, final String field) {
        final Map<String, Object> with = new LinkedHashMap<>(body);
        with.put(field, Solve.UNKNOWN);
        return returns(body) && !returns(with);
    }

    private boolean returns(final Map<String, Object> body) {
        return run(body).build().first(BodyChoice::isReturn).isPresent();
    }

    /** @return each edit of the body that may make the condition hold in the loops' passes, by what it changes */
    public Map<String, Map<String, Object>> edits(final Map<String, Object> body, final Condition c,
            final Rounds rounds) {
        return solve.edits.toHold(body, c, rounds);
    }

    /** @return the side the request took of each gate, from what the agent kept, for a run over its own body */
    public RecordedSides sides(final List<Comparison> kept) {
        return new RecordedSides(lasting.walker, kept);
    }

    /** @return the rows the request's repository calls found, as the queries it ran find them on the database */
    public QueriedRows rows(final List<RecordedQuery> ran, final Connection database) {
        return new QueriedRows(lasting.walker, ran, database);
    }

    /** @return each field the route needs a row for before it is sent, with the row's table (see RowsNeeded) */
    public Map<String, String> rowsNeeded(final Route route) {
        return new RowsNeeded(lasting.rows, paths).of(route);
    }

    /** @return the field whose missing row the route's throw is, with the row's table (see RowsNeeded) */
    public Map<String, String> rowMissingAtTheThrow(final Route route) {
        return new RowsNeeded(lasting.rows, paths).missingAtTheThrow(route);
    }

    /** @return the tables the handler's code saves the rows it makes in (see Makers) */
    public Set<String> tablesMade() {
        return new Makers(lasting.rows).tables(solve.call.handler());
    }

    /** @return the judge of conditions and loops on the body: TRUE or FALSE where it decides one, else the condition */
    public RoundJudge judge(final Map<String, Object> body) {
        return new BodyJudge(solve, body, c -> {
            final Condition set = jvm.applied(c);
            return isOffline(set) ? set : null;
        });
    }

    private boolean isOffline(final Condition c) {
        return Offline.decides(c, owner -> lasting.walker.node(owner) != null);
    }
}
