package io.github.fiftieshousewife.airgap.agent;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import io.github.fiftieshousewife.airgap.agent.settings.NearestFile;
import io.github.fiftieshousewife.airgap.agent.settings.SettingsFile;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import lombok.Getter;

/**
 * The agent's settings: {@code key=value} pairs after {@code =} on its command line, separated by {@code ;}, and the
 * project's settings file. {@code settings}: the file ({@link SettingsFile}), by default the nearest
 * {@code testing/airgap.yaml} at or above the starting folder. {@code mode} ({@link Mode}): the file's unless given
 * here. {@code report}: the report's file. {@code allow}, {@code project} and {@code never}: stand-ins
 * ({@link Allowlist}), package prefixes and targets blocked in every mode, each added to the file's. {@code run}
 * ({@link #getRun()}): {@code local-start} for the loop's starts, where the baseline doesn't count. {@code root}: the
 * build's root. {@code passwords}: {@link #acceptsAnyPassword()}. {@code withoutHooks}: for tests.
 */
public final class Settings {

    static final String LOCAL_START = "local-start";
    private static final Path DEFAULT_FILE = Paths.get("testing", "airgap.yaml");
    private static final Map<String, BiConsumer<Settings, String>> SETTERS = settersByKey();

    @Getter
    private Mode mode = Mode.REFUSE;
    @Getter
    private Path report = Paths.get("build", "airgap", "calls.jsonl");
    private List<String> fileAllow = Collections.emptyList();
    @Getter
    private Allowlist allowlist = new Allowlist(fileAllow);
    private String run;
    private String never = "";
    private List<String> project = Collections.emptyList();
    private Set<String> withoutHooks = Collections.emptySet();
    private String root = System.getProperty("user.dir", ".");
    private SettingsFile file = SettingsFile.read("");
    @Getter
    private Path settingsFile;
    private boolean anyPassword;

    private Settings() {
    }

    private static Map<String, BiConsumer<Settings, String>> settersByKey() {
        final Map<String, BiConsumer<Settings, String>> set = new HashMap<>();
        set.put("mode", (settings, value) -> settings.mode = SettingsSources.modeNamed(value));
        set.put("report", (settings, value) -> settings.report = SettingsSources.path(value));
        set.put("allow", (settings, value) -> settings.allowlist = new Allowlist(
                SettingsSources.plus(settings.fileAllow, value)));
        set.put("run", (settings, value) -> settings.run = value);
        set.put("project", (settings, value) -> settings.project = SettingsSources.plus(settings.project, value));
        set.put("root", (settings, value) -> settings.root = value);
        set.put("never", (settings, value) -> settings.never = value);
        set.put("passwords", (settings, value) -> settings.anyPassword = SettingsSources.anyPassword(value));
        set.put("withoutHooks",
                (settings, value) -> settings.withoutHooks = new LinkedHashSet<>(SettingsSources.list(value)));
        return Collections.unmodifiableMap(set);
    }

    /**
     * @param arguments the agent's arguments, or {@code null} for none
     * @throws IllegalArgumentException for an unknown key or mode, a pair without {@code =}, or a settings file named
     *     that can't be read or is wrong
     */
    public static Settings parse(final String arguments) {
        final Map<String, String> given = SettingsSources.pairs(arguments);
        final Settings settings = new Settings();
        settings.readFile(given.get("settings"), given.getOrDefault("root", settings.root));
        given.remove("settings");
        for (final Map.Entry<String, String> pair : given.entrySet()) {
            SETTERS.get(pair.getKey()).accept(settings, pair.getValue());
        }
        return settings;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The engineer names the settings file")
    private void readFile(final String named, final String rootFolder) {
        final Path path = named == null ? NearestFile.of(DEFAULT_FILE,
                System.getProperty("user.dir", "."), rootFolder) : Paths.get(named);
        if (path == null) {
            return;
        }
        file = SettingsSources.readFile(path);
        settingsFile = path;
        mode = file.getMode() == null ? mode : file.getMode();
        fileAllow = file.getAllow();
        allowlist = new Allowlist(fileAllow);
        project = file.getPackages();
    }

    /** @return package prefixes of the project's own code; empty if not given */
    public List<String> getProject() {
        return Collections.unmodifiableList(project);
    }

    // Whether a kind is refused: file writes and native libraries only if the file says so, others always
    public boolean refuses(final Kind kind) {
        return kind == Kind.FILE_WRITE ? file.isOn("file_writes")
                : kind != Kind.NATIVE_LIBRARY || file.isOn("native_libraries");
    }

    /** @return the folders writes go ahead in unreported, absolute (see {@code root} and {@code write_folders}) */
    public List<String> getProjectFolders() {
        return SettingsSources.projectFolders(root, report, file.getWriteFolders());
    }

    /** @return the pattern of the short host names of production machines, where the agent won't start */
    public String getProductionHosts() {
        return file.getProductionHosts();
    }

    /** @return the Spring profiles that mean production: a context started with one active fails to start */
    public List<String> getProductionProfiles() {
        return file.getProductionProfiles();
    }

    /** @return whether to record the SQL the application sends: always in a local start, else if the file says so */
    public boolean recordsSql() {
        return LOCAL_START.equals(run) || file.isOn("sql");
    }

    /** @return what the {@code never} lists name, the file's and the command line's: refused in every mode */
    public Allowlist getNever() {
        return new Allowlist(SettingsSources.plus(file.getNever(), never));
    }

    /** @return the kind of run, as {@code run} names it: test, application, build or local-start; test if unnamed */
    public String getRun() {
        return run == null ? "test" : run;
    }

    /** @return whether Spring Security accepts any password ({@code passwords=any}), in a test or local-start run */
    public boolean acceptsAnyPassword() {
        return anyPassword && ("test".equals(run) || LOCAL_START.equals(run));
    }

    /** @return the hooks to leave out, by name; empty except when testing the self-check */
    public Set<String> getWithoutHooks() {
        return Collections.unmodifiableSet(withoutHooks);
    }
}
