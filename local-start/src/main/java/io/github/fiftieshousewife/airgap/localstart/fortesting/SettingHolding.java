package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The settings that hold a system's address: those the system names, or else each key in the application's Spring
// settings files, application.properties and application-<profile>.yml and the like, whose value holds one of its
// addresses, such as spring.datasource.url=${POSTGRES_URL:jdbc:postgresql://db.example.com:5432/orders}.
final class SettingHolding {

    private static final List<String> EXTENSIONS = Arrays.asList(".properties", ".yml", ".yaml");
    private static final String STEM = "application";
    private static final Pattern PROPERTY = Pattern.compile("^\\s*([^#!=:\\s][^=:\\s]*)\\s*[=:]\\s*(.*)$");
    private static final Pattern QUOTED = Pattern.compile("^(\"|').*\\1$");
    private static final Pattern YAML_ENTRY = Pattern.compile("^(\\s*)([\\w.\\-\\[\\]]+):\\s*(.*)$");

    private SettingHolding() {
    }

    // Whether the file at this path is Spring's settings: application.properties, or application-<profile>.yml and
    // the like
    static boolean isSpringSettings(final String path) {
        final String name = path.substring(path.lastIndexOf('/') + 1);
        final String stem = EXTENSIONS.stream().filter(name::endsWith).findFirst()
                .map(extension -> name.substring(0, name.length() - extension.length())).orElse("");
        return STEM.equals(stem) || stem.startsWith(STEM + "-") && stem.length() > STEM.length() + 1;
    }

    static List<String> of(final ExternalSystem system, final List<Resource> files) {
        if (!system.getSettings().isEmpty()) {
            return system.getSettings();
        }
        final Set<String> found = new LinkedHashSet<>();
        for (final Resource file : files) {
            final List<String[]> entries = file.getName().endsWith(".properties") ? properties(file.getText())
                    : yaml(file.getText());
            entries.stream().filter(entry -> holdsAnAddress(entry[1], system)).forEach(entry -> found.add(entry[0]));
        }
        return new ArrayList<>(found);
    }

    private static boolean holdsAnAddress(final String value, final ExternalSystem system) {
        return system.getAddresses().stream().anyMatch(value::contains);
    }

    // Each key and value of a properties file, as {key, value}
    static List<String[]> properties(final String text) {
        final List<String[]> entries = new ArrayList<>();
        for (final String line : text.split("\\R")) {
            final Matcher property = PROPERTY.matcher(line);
            if (property.matches()) {
                entries.add(new String[] {property.group(1), property.group(2).trim()});
            }
        }
        return entries;
    }

    // Each scalar of a YAML file, its key the dotted path of the keys above it, as {key, value}
    static List<String[]> yaml(final String text) {
        final List<String[]> entries = new ArrayList<>();
        final YamlPath path = new YamlPath();
        for (final String line : text.split("\\R")) {
            final Matcher entry = YAML_ENTRY.matcher(line);
            if (entry.matches()) {
                final String key = path.at(entry.group(1).length(), entry.group(2));
                if (!entry.group(3).isEmpty()) {
                    entries.add(new String[] {key, unquoted(entry.group(3).trim())});
                }
            }
        }
        return entries;
    }

    private static String unquoted(final String value) {
        return QUOTED.matcher(value).matches() ? value.substring(1, value.length() - 1) : value;
    }
}
