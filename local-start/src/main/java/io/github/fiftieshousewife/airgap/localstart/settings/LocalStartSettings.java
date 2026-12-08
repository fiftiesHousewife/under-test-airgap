package io.github.fiftieshousewife.airgap.localstart.settings;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * The loop's settings, {@code testing/airgap-local-start.json} (schema/airgap-local-start.schema.json): which Gradle
 * task starts the application ({@code bootRun} by default; Maven starts the module's main class), the arguments added
 * to each start (by default the {@code local} profile, and a free port, so a copy already running doesn't stop the
 * start), the log line that says it is ready, how long to wait for it and then for later work, how many starts to try,
 * the systems it reaches with their stand-ins, an external systems list to read more from, the value each stand-in
 * approach gives each kind of system, and the ports on this machine, besides those the loop opens, a start may connect
 * to, how the console shows the loop's progress (as it goes, or in lines when it ends), and how far
 * the loop may choose stand-ins itself (off, propose or apply). {@link #FILE} is where they are, under the build's
 * root, and {@link #CHOSEN} the systems the loop chose, read after the file's own.
 */
@Getter
public final class LocalStartSettings {

    public static final String FILE = "testing/airgap-local-start.json";
    public static final String CHOSEN = "testing/airgap-chosen-systems.json";

    private static final List<String> KEYS = Arrays.asList("$schema", "task", "arguments", "ready_log", "time_limit",
            "settle", "max_starts", "systems", "external_systems_list", "approach_values", "local_ports", "exercise",
            "explore", "console", "automatic");
    private static final int DEFAULT_TIME_LIMIT = 180;
    private static final int DEFAULT_SETTLE = 15;
    private static final int DEFAULT_MAX_STARTS = 30;

    private final String task;
    private final List<String> arguments;
    private final Pattern readyLog;
    private final int timeLimitSeconds;
    private final int settleSeconds;
    private final int maxStarts;
    private final List<ExternalSystem> systems;
    private final Map<String, Map<String, String>> approachValues;
    private final List<Integer> localPorts;
    private final List<String> exercise;
    private final ExploreSettings explore;
    private final boolean shownAsItGoes;
    private final String automatic;
    @Getter(AccessLevel.NONE)
    private final Map<?, ?> json;

    private LocalStartSettings(final Map<?, ?> read, final List<ExternalSystem> systems) {
        this.task = Values.text(read, "task", "bootRun");
        this.arguments = read.containsKey("arguments") ? Values.texts(read, "arguments")
                : Arrays.asList("--spring.profiles.active=local", "--server.port=0");
        this.readyLog = Pattern.compile(Values.text(read, "ready_log", "Started \\S+ in [0-9.]+ seconds"));
        this.timeLimitSeconds = Values.number(read, "time_limit", DEFAULT_TIME_LIMIT);
        this.settleSeconds = Values.number(read, "settle", DEFAULT_SETTLE);
        this.maxStarts = Values.number(read, "max_starts", DEFAULT_MAX_STARTS);
        this.systems = Collections.unmodifiableList(systems);
        this.approachValues = readApproachValues(Values.map(read, "approach_values"));
        this.localPorts = Collections.unmodifiableList(Values.numbers(read, "local_ports"));
        this.exercise = Collections.unmodifiableList(Values.texts(read, "exercise"));
        this.explore = ExploreSettings.of(Values.map(read, "explore"));
        this.shownAsItGoes = !"lines".equals(Values.text(read, "console", "steps"));
        this.automatic = Values.text(read, "automatic", "off");
        this.json = read;
    }

    /**
     * @param root the build's root
     * @return the settings in its {@link #FILE}, or the defaults if there is none
     * @throws IOException if the file, or the external systems list it names, can't be read or isn't right
     */
    public static LocalStartSettings read(final File root) throws IOException {
        final File file = new File(root, FILE);
        final String text = TextFiles.readOr(file, "{}");
        final File chosen = new File(root, CHOSEN);
        try {
            return parse(text, root).withChosen(SystemLists.chosenIn(TextFiles.readOr(chosen, "{}")));
        } catch (IllegalArgumentException wrong) {
            throw new IOException(file + " or " + chosen + " isn't right: " + wrong.getMessage(), wrong);
        }
    }

    /**
     * @return these settings with no schema for a system local start chose: the application makes its own, as
     *     its migrations or Hibernate do, so a schema local start inferred or would infer must not be made first
     */
    public LocalStartSettings withNoSchemaForChosenSystems() {
        return new LocalStartSettings(json, systems.stream().map(system -> system.getChosenBy() == null ? system
                : system.toBuilder().schema(null).build()).collect(Collectors.toList()));
    }

    /**
     * @param chosen systems the loop chose for calls that reached none of these
     * @return these settings with them after their own systems, but one whose id or address one of these has
     */
    public LocalStartSettings withChosen(final List<ExternalSystem> chosen) {
        final List<ExternalSystem> all = new ArrayList<>(systems);
        chosen.stream().filter(each -> all.stream().noneMatch(kept -> SystemLists.sameIdOrAddress(kept, each)))
                .forEach(all::add);
        return new LocalStartSettings(json, all);
    }

    /**
     * @param text the settings, as JSON
     * @param root the build's root, which an external systems list's path is relative to
     * @return the settings, with the external systems list's systems after the file's own
     * @throws IOException if the external systems list can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A file the project's own settings name")
    public static LocalStartSettings parse(final String text, final File root) throws IOException {
        final Object read = JsonText.parse(text);
        final Map<?, ?> settings = Values.object(read, "the settings");
        Values.onlyKnown(settings, KEYS, "the settings");
        final List<ExternalSystem> systems = new ArrayList<>();
        for (final Object entry : Values.list(settings, "systems")) {
            systems.add(ExternalSystem.of(Values.object(entry, "each of systems")));
        }
        final String list = Values.text(settings, "external_systems_list", null);
        if (list != null) {
            systems.addAll(SystemLists.fromCalm(new File(root, list)));
        }
        return new LocalStartSettings(settings, systems);
    }

    private static Map<String, Map<String, String>> readApproachValues(final Map<?, ?> read) {
        final Map<String, Map<String, String>> values = new LinkedHashMap<>();
        for (final Object approach : read.keySet()) {
            values.put(String.valueOf(approach), Values.textMap(read, String.valueOf(approach)));
        }
        return values;
    }

    /** @return whether the explorer's settings say {@code "passwords": "any"}, so no password is checked */
    public boolean isAnyPassword() {
        return getExplore() != null && getExplore().isAnyPassword();
    }
}
