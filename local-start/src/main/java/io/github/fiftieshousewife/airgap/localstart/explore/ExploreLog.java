package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.json.JsonWriting;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// What the explorer did, one JSON line a request (schema/airgap-explore.schema.json): the route, the names of the
// fields it gave, never their values, since a login's may be among them; the status, where it ended; and how many
// statements the application sent for the first time. A last line sums up: routes found, tried and answered,
// statements found, and each route never answered with a 2xx.
final class ExploreLog implements Closeable {

    private final Writer out;

    ExploreLog(final File file) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        this.out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8);
    }

    void sent(final Route route, final Page page, final int found) throws IOException {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("method", route.getMethod());
        line.put("path", route.getUrl().getPath());
        line.put("fields", new ArrayList<>(route.getFields().keySet()));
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
        write(java.util.Collections.singletonMap("summary", summary));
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
