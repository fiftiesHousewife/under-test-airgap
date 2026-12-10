package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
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
import java.util.stream.Collectors;

// What the explorer did, one JSON line a request (schema/airgap-explore.schema.json): the route, the names of the
// fields it gave, never their values, since a login's may be among them, and the button it pressed; the status, where
// it ended; the start of a 4xx or 5xx response, which says why; and how many statements the application sent for the
// first time. A last line sums up each start's run: routes found, tried and answered, statements found, each route
// never answered with a 2xx, each answered with a server error, with why (see ServerError), and each field an API
// document marks optional that a 400 named as missing (see DocumentMismatches); or, if the start replayed the approved
// behaviours, how many answered as approved and how each other differed. It tells the console as it goes, each tenth
// of the most it may send, a most that grows as the explorer finds routes, so the bar can go back. A loop's first run
// writes the file afresh, and each later start's run is added after it, keeping every start's lines.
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

    // How many requests are sent, of the most there may be when there is a most
    private String howFar() {
        return most > 0 ? requests + " of " + most + " HTTP requests" : requests + " HTTP requests";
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
        if (!route.getButton().isEmpty()) {
            line.put("button", route.getButton());
        }
        line.put("status", page.getStatus());
        line.put("ended_at", page.getUrl().getPath());
        line.put("new_statements", found);
        page.refusal().ifPresent(text -> line.put("response", text));
        write(line);
    }

    // Why the route was first answered with a server error, if it was (see ServerError)
    void failed(final Route route, final String why) throws IOException {
        serverErrors.after(route.key(), why);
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
        progress.bar("explore", 1, routes.size() + " routes, " + statements + " SQL statements in all, "
                + unanswered.size() + " never got a 2xx response");
    }

    // A replay's last line: how many approved behaviours were sent again, how many answered as approved, and how each
    // other differed
    void compared(final List<Behaviour> approved, final List<Behaviour> answered) throws IOException {
        final List<String> differed = new ArrayList<>();
        for (int each = 0; each < answered.size(); each++) {
            final String difference = answered.get(each).differenceFrom(approved.get(each));
            if (difference != null) {
                differed.add(difference);
            }
        }
        final Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("replayed", answered.size());
        summary.put("as_approved", answered.size() - differed.size());
        summary.put("differed", differed);
        write(Collections.singletonMap("replay", summary));
        progress.row("[=] replayed " + answered.size() + " behaviours, " + (answered.size() - differed.size())
                + " as approved");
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
