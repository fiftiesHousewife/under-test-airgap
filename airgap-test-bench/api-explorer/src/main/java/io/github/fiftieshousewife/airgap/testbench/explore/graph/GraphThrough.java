package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.InAppSolver;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.JvmState;
import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import lombok.Builder;

// Each create sent through its handler's graph, for GraphCreates: its solve, read once over the application's classes,
// which are indexed once for every create; the body chosen from the document's example with the values given, any a
// person gave for the create over those; the rows that body's route needs; and the loop of requests, each edited at the
// gates nearest where the one before threw, until one gets a 2xx
@Builder
final class GraphThrough implements GraphCreates.Through {

    private static final int MOST_ROUTES = 8;
    private final KeptApplication app;
    private final URL base;
    private final String document;
    private final ClassLoader loader;
    private final InAppSolver classes;
    private final Connection database;
    private final JvmState jvm;
    private final Sending sending;
    private final Consumer<Map<String, Object>> log;
    @Builder.Default private final Map<String, Map<String, Object>> given = Collections.emptyMap();
    private final Map<String, CreateDocument> documents = new HashMap<>();
    private final Map<String, GraphSolve> solves = new HashMap<>();
    private final Map<String, Set<String>> tablesMade = new HashMap<>();

    interface Sending {
        GraphLoop.Sender of(CreateDocument create, Map<String, String> path, RequestEvidence evidence)
                throws IOException;
    }

    // The rows the route chosen from the example needs, but for a field the person gave a value for
    @Override
    public Map<String, String> needs(final String create) throws IOException {
        final CreateDocument document = documented(create);
        final GraphSolve solve = solve(create, document);
        final Map<String, Object> asked = given.getOrDefault(create, Collections.emptyMap());
        final Choice chosen = chosen(solve, document.example(asked));
        final Map<String, String> needs = chosen.getRoute() == null ? new LinkedHashMap<>()
                : new LinkedHashMap<>(solve.rowsNeeded(chosen.getRoute()));
        needs.keySet().removeAll(asked.keySet());
        return needs;
    }

    // The tables the create's code makes rows in, read once; none, logged, where its handler can't be read
    @Override
    public Set<String> makes(final String create) {
        return tablesMade.computeIfAbsent(create, this::tablesOf);
    }

    private Set<String> tablesOf(final String create) {
        try {
            return solve(create, documented(create)).tablesMade();
        } catch (IOException unread) {
            log.accept(Collections.singletonMap("unread", String.format(Locale.ROOT, "%s: %s", create,
                    unread.getMessage())));
            return Collections.emptySet();
        }
    }

    @Override
    public GraphCreates.Made sent(final String create, final Map<String, Object> rows, final GraphCreates.Rows more)
            throws IOException {
        final CreateDocument document = documented(create);
        final GraphSolve solve = solve(create, document);
        final Map<String, Object> values = new LinkedHashMap<>(rows);
        values.putAll(given.getOrDefault(create, Collections.emptyMap()));
        final RequestEvidence evidence = new RequestEvidence(solve, app.record(), database);
        final GraphLoop.Ended ended = GraphLoop.builder()
                .sending(sending.of(document, document.pathValues(values), evidence))
                .near(near(document, solve, evidence).rows(more).build())
                .log(log)
                .build()
                .run(chosen(solve, document.example(values)).getBody());
        logged(create, ended);
        return made(create, ended, evidence);
    }

    private NearEdits.NearEditsBuilder near(final CreateDocument document, final GraphSolve solve,
            final RequestEvidence evidence) throws IOException {
        return NearEdits.builder()
                .solve(solve)
                .evidence(evidence)
                .shapes(document.shapes())
                .log(log);
    }

    private GraphCreates.Made made(final String create, final GraphLoop.Ended ended, final RequestEvidence evidence)
            throws IOException {
        final GraphSent last = ended.getSent();
        return last.isSuccess()
                ? new GraphCreates.Made(Next.made(String.join(" ", makes(create))), evidence.keysMadeBy(last.getId()))
                : new GraphCreates.Made(Next.stopped(String.format(Locale.ROOT, "%d at %s", last.getStatus(),
                        last.thrownAt())), Collections.emptyMap());
    }

    private CreateDocument documented(final String create) throws IOException {
        final CreateDocument known = documents.get(create);
        if (known != null) {
            return known;
        }
        final CreateDocument found = CreateDocument.of(document, base, create);
        documents.put(create, found);
        return found;
    }

    private GraphSolve solve(final String create, final CreateDocument document) throws IOException {
        final GraphSolve known = solves.get(create);
        if (known != null) {
            return known;
        }
        final GraphSolve solve = classes.solve(app.call(document, base, loader));
        solve.judgeWith(jvm);
        solve.readRowsFrom(database);
        solves.put(create, solve);
        return solve;
    }

    // The body of the first route to the return chosen from the example, else the example, with no route
    private static Choice chosen(final GraphSolve solve, final Map<String, Object> example) {
        solve.startFrom(example);
        final List<Choice> chosen = solve.chosen(example, MOST_ROUTES);
        return chosen.isEmpty() ? new Choice(example, null, Collections.emptyList()) : chosen.get(0);
    }

    private void logged(final String create, final GraphLoop.Ended ended) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended.getSent().getStatus());
        line.put("body", ended.getBody());
        line.put("response", ended.getSent().getResponse());
        log.accept(line);
    }
}
