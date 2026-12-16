package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.counts.StatusCounts;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ExploredServerErrors;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.time.Clock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// What the explorer did, one JSON line a request (schema/airgap-explore.schema.json): the route, the fields sent and
// their values, a secret's and the settings' withheld (see Behaviour), the button pressed, the status, where it ended,
// the start of a 4xx or 5xx response and a 5xx's exception, and how many statements were new. A last line sums up each
// start's run: routes found, tried and answered, statements, each route never answered with a 2xx, each server error
// with why (see ServerError), and each optional field a 400 named as missing (see DocumentMismatches); or, for a
// replay, how many as approved and how each other differed. Each request's line holds when it was sent, so the time
// the explorer took between two shows. A loop's first run writes it afresh, and the sources log beside it (see
// SourcesLog); later starts add.
final class ExploreLog implements Closeable {

    private static final int STEPS = 10;

    private final Writer out;
    private Progress progress = Progress.NONE;
    private Clock clock = Clock.systemUTC();
    private int most;
    private int requests;
    private int foundSoFar;
    private int shown;
    private final ExploredServerErrors serverErrors;
    private final StatusCounts statuses = new StatusCounts();
    private Map<String, String> sentValues = new LinkedHashMap<>();

    ExploreLog(final File file, final boolean added) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        if (!added) {
            Files.deleteIfExists(new File(file.getAbsoluteFile().getParentFile(), SourcesLog.FILE).toPath());
        }
        this.out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                added ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        this.serverErrors = new ExploredServerErrors(file.getAbsoluteFile().getParentFile());
    }

    // Tells the console how far the explorer has got, and each line when its request was sent
    ExploreLog showing(final Progress told, final Clock time) {
        this.progress = told;
        this.clock = time;
        return this;
    }

    // The most requests there may be, as it stands: the bar is shown again at the next tenth of it
    void limitedTo(final int mostRequests) {
        most = mostRequests;
        shown = Math.min(shown, most > 0 ? requests * STEPS / most : 0);
    }

    // The console told what is being sent now, and each tenth of the most there may be, how far the explorer has got
    private void told(final Route route) {
        progress.now(String.format(Locale.ROOT, "exploring: %s HTTP requests, %d new SQL statements; %s %s",
                most > 0 ? requests + " of " + most : requests, foundSoFar, route.getMethod(),
                Urls.shown(route.getUrl().getPath())));
        if (most > 0 && requests * STEPS / most > shown) {
            shown = requests * STEPS / most;
            progress.bar("explore", (double) requests / most, statuses.row(requests, foundSoFar));
        }
    }

    Behaviour sending(final Behaviour behaviour) {
        sentValues = behaviour.shownValues();
        return behaviour;
    }

    void sent(final Route route, final Page page, final int found) throws IOException {
        requests++;
        foundSoFar += found;
        statuses.count(Urls.shown(route.key()), page.getStatus());
        told(route);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("sent_at", clock.instant().toString());
        line.put("method", route.getMethod());
        line.put("path", Urls.shown(route.getUrl().getPath()));
        line.put("fields", new ArrayList<>(route.getFields().keySet()));
        line.put("values", sentValues);
        if (!route.getButton().isEmpty()) {
            line.put("button", route.getButton());
        }
        line.put("status", page.getStatus());
        line.put("ended_at", page.getUrl().getPath());
        line.put("new_statements", found);
        line.putAll(page.shown());
        write(line);
    }

    // Why the route was first answered with a server error, if it was (see ServerError), and what its request threw
    void failed(final Route route, final String why, final Page page) throws IOException {
        serverErrors.after(route.key(), why, page.getThrown());
    }

    void summary(final Collection<Route> routes, final int statements) throws IOException {
        final List<String> unanswered = routes.stream().filter(route -> route.getAnswered() == 0)
                .map(route -> Urls.shown(route.key())).collect(Collectors.toList());
        final Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("routes", routes.size());
        summary.put("tried", routes.stream().filter(route -> route.getTries() > 0).count());
        summary.put("answered", routes.size() - unanswered.size());
        summary.put("statements", statements);
        summary.put("never_answered", unanswered);
        summary.put("server_errors", serverErrors.shown());
        DocumentMismatches.addTo(summary, routes, progress);
        write(Collections.singletonMap("summary", summary));
        progress.bar("explore", 1, String.format(Locale.ROOT, "%d endpoints: %s got a 2xx, %d got none;"
                + " %d SQL statements in all", routes.size(), summary.get("answered"), unanswered.size(), statements));
    }

    // A replay's last line: how many behaviours were sent again, how many as approved, and how each other differed
    void compared(final List<Behaviour> approved, final List<Behaviour> answered) throws IOException {
        final Map<String, Object> summary = ReplaySummary.of(approved, answered);
        write(Collections.singletonMap("replay", summary));
        progress.row(String.format(Locale.ROOT, "[=] replayed %d behaviours, %s as approved", answered.size(),
                summary.get("as_approved")));
    }

    private void write(final Map<String, ?> line) throws IOException {
        out.write(JsonWriting.of(line) + "\n");
        out.flush();
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
