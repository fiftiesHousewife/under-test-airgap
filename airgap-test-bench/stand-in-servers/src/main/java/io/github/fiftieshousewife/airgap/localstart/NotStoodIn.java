package io.github.fiftieshousewife.airgap.localstart;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Why the loop stops, for a person, at a refused call no system stands in for: a program the start ran, or a file it
// read or wrote outside the project. Each says what to do instead of adding a system.
final class NotStoodIn {

    private static final Map<String, String> REASONS = byKind();

    private NotStoodIn() {
    }

    // Why the call stops the loop, naming what it reached; null for a call a system may stand in for
    static String why(final RefusedCall call) {
        final String reason = REASONS.get(call.getKind());
        return reason == null ? null : reason.replace("{target}", String.valueOf(call.getTarget()));
    }

    private static Map<String, String> byKind() {
        final Map<String, String> reasons = new LinkedHashMap<>();
        reasons.put("process", "a program can't be stood in for: turn off what starts it (Spring Boot's Docker"
                + " Compose support: --spring.docker.compose.enabled=false), or allow it in testing/airgap.yaml if"
                + " it is safe");
        reasons.put("file-read", "a file outside source control isn't a system to stand in for: if every machine"
                + " needs it, add it to source control or to what the build makes; if it is safe to read, allow it"
                + " in testing/airgap.yaml with a file: entry (file:{target})");
        reasons.put("file-write", "a write outside the project isn't a system to stand in for: write inside the"
                + " build's folder instead, or name the folder in write_folders in testing/airgap.yaml");
        return Collections.unmodifiableMap(reasons);
    }
}
