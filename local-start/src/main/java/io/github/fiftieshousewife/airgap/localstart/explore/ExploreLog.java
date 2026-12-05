package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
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
import java.util.Map;
import java.util.stream.Collectors;

// What the explorer did, one JSON line a request (schema/airgap-explore.schema.json): the route, the names of the
// fields it gave, never their values, since a login's may be among them, and the button it pressed; the status, where
// it ended; and how many statements the application sent for the first time. A last line sums up each start's run:
// routes found, tried and answered, statements found, each route never answered with a 2xx, and each answered with a
// server error, with why (see ServerError); or, if the start replayed the approved behaviours, how many answered as
// approved and how each other differed. It tells the console as it goes. A loop's first run writes the file afresh, and
// each later start's run is added after it, so a start that found statements keeps its lines.
final class ExploreLog implements Closeable {

    private static final int STEPS = 5;

    private final Writer out;
    private Progress progress = Progress.NONE;
    private int most;
    private int requests;
    private int foundSoFar;
    private int shown;

    ExploreLog(final File file, final boolean added) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        this.out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                added ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    // Tells the console how far the explorer has got, each fifth of the most it may send
    ExploreLog showing(final Progress told, final int mostRequests) {
        this.progress = told;
        this.most = mostRequests;
        return this;
    }

    void sent(final Route route, final Page page, final int found) throws IOException {
        requests++;
        foundSoFar += found;
        if (most > 0 && requests * STEPS / most > shown) {
            shown = requests * STEPS / most;
            progress.bar("explore", (double) requests / most,
                    requests + " requests, " + foundSoFar + " new statements");
        }
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("method", route.getMethod());
        line.put("path", route.getUrl().getPath());
        line.put("fields", new ArrayList<>(route.getFields().keySet()));
        if (!route.getButton().isEmpty()) {
            line.put("button", route.getButton());
        }
        line.put("status", page.getStatus());
        line.put("ended_at", page.getUrl().getPath());
        line.put("new_statements", found);
        write(line);
    }

    void summary(final Collection<Route> routes, final int statements) throws IOException {
        final List<String> unanswered = new ArrayList<>();
        routes.stream().filter(route -> route.getAnswered() == 0).forEach(route -> unanswered.add(route.key()));
        final Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("routes", routes.size());
        summary.put("tried", routes.stream().filter(route -> route.getTries() > 0).count());
        summary.put("answered", routes.size() - unanswered.size());
        summary.put("statements", statements);
        summary.put("never_answered", unanswered);
        summary.put("server_errors", routes.stream().filter(route -> route.getServerError() != null)
                .map(route -> route.key() + ": " + route.getServerError()).collect(Collectors.toList()));
        write(Collections.singletonMap("summary", summary));
        progress.bar("explore", 1, routes.size() + " routes, " + statements + " statements in all, "
                + unanswered.size() + " never responded");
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
        out.write(JsonWriting.of(line));
        out.write('\n');
        out.flush();
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
