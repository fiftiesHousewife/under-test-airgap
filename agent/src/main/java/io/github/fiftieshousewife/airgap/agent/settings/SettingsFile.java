package io.github.fiftieshousewife.airgap.agent.settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * A project's settings file, {@code testing/airgap.yaml}, checked by the rules of
 * {@code schema/airgap-settings.schema.json}: its mode, and the stand-ins its {@code allow} list names, each with the
 * reason it's allowed; the project's own {@code packages}, so the report names the project's line that made each call
 * however the agent is started; the folders outside the project its tests may write in ({@code write_folders}), each
 * with its reason; the targets refused in every mode, whatever else allows them ({@code never}); and whether
 * writes elsewhere ({@code file_writes}) and native libraries ({@code native_libraries})
 * are refused or only reported, as they are by default; {@code production_profiles}, the Spring profiles that fail
 * start-up; {@code production_hosts}, the pattern of the host names the agent won't start on; and {@code sql},
 * whether test runs record the SQL the application sends ({@code record}; {@code off} by default, since a local start
 * always records it).
 */
public final class SettingsFile {

    public static final List<String> DEFAULT_PRODUCTION_PROFILES = Collections.unmodifiableList(
            Arrays.asList("prod", "production", "live"));
    public static final String DEFAULT_PRODUCTION_HOSTS = ".*p";
    private static final Map<String, BiConsumer<SettingsFile, Object>> KEYS = setters();

    private Mode mode;
    private final List<String> allow = new ArrayList<>();
    private final List<String> never = new ArrayList<>();
    private final List<String> writeFolders = new ArrayList<>();
    private final List<String> packages = new ArrayList<>();
    private List<String> productionProfiles = DEFAULT_PRODUCTION_PROFILES;
    private String productionHosts = DEFAULT_PRODUCTION_HOSTS;
    private final Set<String> switchedOn = new HashSet<>();

    private SettingsFile() {
    }

    private static Map<String, BiConsumer<SettingsFile, Object>> setters() {
        final Map<String, BiConsumer<SettingsFile, Object>> keys = new LinkedHashMap<>();
        keys.put("mode", SettingsFile::setMode);
        keys.put("allow", (file, value) -> file.allow.addAll(ListedSettings.allow(value)));
        keys.put("never", (file, value) -> file.never.addAll(ListedSettings.never(value)));
        keys.put("packages", SettingsFile::setPackages);
        keys.put("production_profiles", SettingsFile::setProductionProfiles);
        keys.put("production_hosts", SettingsFile::setProductionHosts);
        keys.put("file_writes", (file, value) -> file.setOn("file_writes", value, "refuse"));
        keys.put("native_libraries", (file, value) -> file.setOn("native_libraries", value, "refuse"));
        keys.put("sql", (file, value) -> file.setOn("sql", value, "record"));
        keys.put("write_folders", (file, value) -> file.writeFolders.addAll(ListedSettings.writeFolders(value)));
        keys.put("skills", (ignoredFile, value) -> SettingsEntries.oneOf("skills", value, "true", "false"));
        return Collections.unmodifiableMap(keys);
    }

    /**
     * @param text the file's text
     * @return its settings
     * @throws IllegalArgumentException saying what is wrong, and on which line where the YAML itself is wrong
     */
    public static SettingsFile read(final String text) {
        final SettingsFile file = new SettingsFile();
        for (final Map.Entry<String, Object> key : Yaml.read(text).entrySet()) {
            final BiConsumer<SettingsFile, Object> setter = KEYS.get(key.getKey());
            if (setter == null) {
                throw new IllegalArgumentException("unknown setting '" + key.getKey() + "'; known settings: "
                        + new ArrayList<>(KEYS.keySet()));
            }
            setter.accept(file, key.getValue());
        }
        return file;
    }

    private void setMode(final Object value) {
        mode = Mode.valueOf(SettingsEntries.oneOf("mode", value, "refuse", "report", "log", "off")
                .toUpperCase(Locale.ROOT));
    }

    private void setPackages(final Object value) {
        for (final Object prefix : SettingsEntries.list("packages", value, "package prefixes, such as com.example.")) {
            packages.add(SettingsEntries.word("packages entry", prefix));
        }
    }

    private void setProductionProfiles(final Object value) {
        productionProfiles = new ArrayList<>();
        for (final Object profile : SettingsEntries.list("production_profiles", value, "Spring profile names")) {
            productionProfiles.add(SettingsEntries.text("production_profiles entry", profile));
        }
    }

    private void setProductionHosts(final Object value) {
        productionHosts = SettingsEntries.pattern("production_hosts", value);
    }

    /** @return the pattern a production machine's short host name matches; {@code .*p} by default */
    public String getProductionHosts() {
        return productionHosts;
    }

    // A key with two values: the default, and the one that turns it on (refuse, for file_writes; record, for sql)
    private void setOn(final String key, final Object value, final String on) {
        if (on.equals(SettingsEntries.oneOf(key, value, "sql".equals(key) ? "off" : "report", on))) {
            switchedOn.add(key);
        }
    }

    /** @return the file's mode, or {@code null} if it doesn't set one */
    public Mode getMode() {
        return mode;
    }

    /** @return the targets its {@code allow} list names */
    public List<String> getAllow() {
        return Collections.unmodifiableList(allow);
    }

    /** @return the targets its {@code never} list names, refused whatever else allows them */
    public List<String> getNever() {
        return Collections.unmodifiableList(never);
    }

    /** @return the folders its {@code write_folders} list names, as written */
    public List<String> getWriteFolders() {
        return Collections.unmodifiableList(writeFolders);
    }

    /** @return the package prefixes of the project's own code its {@code packages} list names */
    public List<String> getPackages() {
        return Collections.unmodifiableList(packages);
    }

    /**
     * @param key {@code file_writes}, {@code native_libraries} or {@code sql}
     * @return true if the file sets it to {@code refuse}, or {@code sql} to {@code record}; none is by default
     */
    public boolean isOn(final String key) {
        return switchedOn.contains(key);
    }

    /** @return the Spring profiles that mean production: those the file names, or prod, production and live */
    public List<String> getProductionProfiles() {
        return Collections.unmodifiableList(productionProfiles);
    }
}
