package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The first exception the agent kept for a request the explorer sent, from <report>-requests.jsonl, read as it grows
// and kept by the request's id, as the agent writes each before the response is sent: a request's may be asked for
// more than once, by the browser sorting its cause and by the create that sent it. A line has causes only when the
// exception had any
final class ThrownExceptions {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-requests.jsonl");

    private static final Pattern CLASS_END = Pattern.compile(": ", Pattern.LITERAL);
    private final GrowingFile requests;
    private final Map<String, Thrown> kept = new HashMap<>();

    ThrownExceptions(final File folder) throws IOException {
        this.requests = new GrowingFile(new File(folder, FILE));
        requests.gained();
    }

    Optional<Thrown> of(final String id) throws IOException {
        for (final String line : requests.gained().split("\n")) {
            if (!line.isEmpty()) {
                final Map<?, ?> thrown = (Map<?, ?>) JsonText.parse(line);
                kept.putIfAbsent(String.valueOf(thrown.get("id")), read(thrown));
            }
        }
        return Optional.ofNullable(kept.get(id));
    }

    private static Thrown read(final Map<?, ?> thrown) {
        final Object listed = thrown.get("causes");
        final List<?> causes = listed instanceof List ? (List<?>) listed : Collections.emptyList();
        final List<String> classes = new ArrayList<>();
        final Object thrownClass = thrown.get("class");
        classes.add(simple(String.valueOf(thrownClass)));
        final StringBuilder text = new StringBuilder(Values.text(thrown, "message", ""));
        causes.forEach(cause -> {
            final String shown = String.valueOf(cause);
            classes.add(simple(CLASS_END.split(shown, 2)[0]));
            text.append('\n').append(shown);
        });
        final String deepest = causes.isEmpty() ? ""
                : String.format(Locale.ROOT, ", caused by %s", causes.get(causes.size() - 1));
        return new Thrown(classes, String.format(Locale.ROOT, "%s: %s%s at %s", thrownClass,
                Values.text(thrown, "message", ""), deepest, thrown.get("at")),
                new Fault(text.toString(), String.valueOf(thrownClass), String.valueOf(thrown.get("at")))
                        .withFrames(framesOf(thrown)));
    }

    // Every frame the agent kept, the one the exception was thrown at first; that one alone for a record without them
    private static List<String> framesOf(final Map<?, ?> thrown) {
        final Object frames = thrown.get("frames");
        return frames instanceof List && !((List<?>) frames).isEmpty()
                ? ((List<?>) frames).stream().map(String::valueOf).collect(Collectors.toList())
                : Collections.singletonList(String.valueOf(thrown.get("at")));
    }

    private static String simple(final String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
