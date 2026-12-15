package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.counts.StatusCounts;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ExploredServerErrors;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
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
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// What the explorer did, one JSON line a request (schema/airgap-explore.schema.json): the route, the fields sent and
// their values, a secret's and the settings' withheld (see Behaviour), the button pressed, the status, where it ended,
// the start of a 4xx or 5xx response and a 5xx's exception, and how many statements were new. A last line sums up each
// start's run: routes found, tried and answered, statements, each route never answered with a 2xx, each server error
// with why (see ServerError), and each optional field a 400 named as missing (see DocumentMismatches); or, for a
// replay, how many as approved and how each other differed. A loop's first run writes it afresh; later starts add.
final class ExploreLog implements Closeable {

    private static final int STEPS = 10;

    private final Writer out;
    private Progress progress = Progress.NONE;
    private int most;
    private int requests;
    private int foundSoFar;
    private int shown;
    private final ExploredServerErrors serverErrors;
    private final StatusCounts statuses = new StatusCounts();
    private Map<String, String> sentValues = new LinkedHashMap<>();

    ExploreLog(final File file, final boolean added) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        this.out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                added ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        this.serverErrors = new ExploredServerErrors(file.getAbsoluteFile().getParentFile());
    }

    // Tells the console how far the explorer has got
    ExploreLog showing(final Progress told) {
        this.progress = told;
        return this;
    }

    // The most requests there may be, as it stands: the bar is shown again at the next tenth of it
    void limitedTo(final int mostRequests) {
        most = mostRequests;
        shown = Math.min(shown, most > 0 ? requests * STEPS / most : 0);
    }

    // The console told what is being sent now, and each tenth of the most there may be, how far the explorer has got
    private void told(final Route route) {
        progress.now(String.format(Locale.ROOT, "exploring: %s, %d new SQL statements; %s %s", howFar(), foundSoFar,
                route.getMethod(), Urls.shown(route.getUrl().getPath())));
        if (most > 0 && requests * STEPS / most > shown) {
            shown = requests * STEPS / most;
            progress.bar("explore", (double) requests / most, statuses.row(requests, foundSoFar));
        }
    }

    private String howFar() {
        return most > 0 ? requests + " of " + most + " HTTP requests" : requests + " HTTP requests";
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
        final List<String> differed = IntStream.range(0, answered.size())
                .mapToObj(each -> answered.get(each).differenceFrom(approved.get(each))).filter(Objects::nonNull)
                .collect(Collectors.toList());
        final int same = answered.size() - differed.size();
        final Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("replayed", answered.size());
        summary.put("as_approved", same);
        summary.put("differed", differed);
        write(Collections.singletonMap("replay", summary));
        progress.row(String.format(Locale.ROOT, "[=] replayed %d behaviours, %d as approved", answered.size(), same));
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
