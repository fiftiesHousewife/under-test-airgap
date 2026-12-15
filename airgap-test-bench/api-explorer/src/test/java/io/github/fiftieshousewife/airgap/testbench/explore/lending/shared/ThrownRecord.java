package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The exceptions the small lending API's requests met, written beside its SQL record as the agent writes an
// application's: by the request's id, with the frame it was thrown at and the frames outside the JDK, innermost first
public final class ThrownRecord {

    private static final int FRAMES = 8;
    private final Path file;

    public ThrownRecord(final Path record) {
        this.file = record.resolveSibling("calls-requests.jsonl");
    }

    public void write(final String request, final Throwable thrown) throws IOException {
        if (request == null) {
            return;
        }
        final List<String> frames = Arrays.stream(thrown.getStackTrace()).map(ThrownRecord::frame)
                .filter(frame -> !frame.startsWith("java.") && !frame.startsWith("jdk.")).limit(FRAMES)
                .collect(Collectors.toList());
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("id", request);
        line.put("class", thrown.getClass().getName());
        line.put("message", thrown.getMessage());
        line.put("at", frames.isEmpty() ? null : frames.get(0));
        line.put("causes", causes(thrown));
        line.put("frames", frames);
        Files.write(file, (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // Each cause, outermost first, as its class and its message
    private static List<String> causes(final Throwable thrown) {
        final List<String> causes = new ArrayList<>();
        for (Throwable cause = thrown.getCause(); cause != null; cause = cause.getCause()) {
            causes.add(String.format(Locale.ROOT, "%s: %s", cause.getClass().getName(), cause.getMessage()));
        }
        return causes;
    }

    private static String frame(final StackTraceElement element) {
        return String.format(Locale.ROOT, "%s.%s:%d", element.getClassName(), element.getMethodName(),
                element.getLineNumber());
    }
}
