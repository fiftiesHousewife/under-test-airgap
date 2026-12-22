package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.JvmState;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The settings of the application's JVM, from the last line of {@code <report>-jvm-settings.jsonl} the agent wrote:
 * its locales, time zone, charset and system properties, for the judge to compute with in place of its own JVM's.
 * {@link JvmState#unknown()} where the agent wrote none. A property it hid or changed, by its name or for the
 * credentials in it, is listed as hidden, with no value.
 */
public final class JvmSettingsRecord {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-jvm-settings.jsonl");
    private static final List<String> SETTINGS = Arrays.asList("locale", "formatLocale", "displayLocale", "timeZone",
            "charset");

    private JvmSettingsRecord() {
    }

    /**
     * @param folder where the agent's report is
     * @return the settings it last wrote
     * @throws IOException if the record can't be read
     */
    public static JvmState latest(final File folder) throws IOException {
        final File record = new File(folder, FILE);
        if (!record.isFile()) {
            return JvmState.unknown();
        }
        final List<String> lines = Files.readAllLines(record.toPath(), StandardCharsets.UTF_8);
        return lines.stream()
                .filter(line -> !line.trim().isEmpty())
                .reduce((ignoredEarlier, later) -> later)
                .map(line -> of((Map<?, ?>) JsonText.parse(line)))
                .orElseGet(JvmState::unknown);
    }

    static JvmState of(final Map<?, ?> line) {
        final Map<String, String> settings = new HashMap<>();
        SETTINGS.stream()
                .filter(name -> line.get(name) instanceof String)
                .forEach(name -> settings.put(name, (String) line.get(name)));
        final Map<String, String> properties = new HashMap<>();
        final Set<String> hidden = new HashSet<>();
        final Object listed = line.get("properties");
        if (listed instanceof List) {
            ((List<?>) listed).stream()
                    .map(each -> (Map<?, ?>) each)
                    .forEach(each -> property(each, properties, hidden));
        }
        return new JvmState(settings, properties, hidden);
    }

    private static void property(final Map<?, ?> each, final Map<String, String> properties,
            final Set<String> hidden) {
        final String name = String.valueOf(each.get("name"));
        if (Boolean.TRUE.equals(each.get("hidden"))) {
            hidden.add(name);
        } else {
            properties.put(name, String.valueOf(each.get("value")));
        }
    }
}
