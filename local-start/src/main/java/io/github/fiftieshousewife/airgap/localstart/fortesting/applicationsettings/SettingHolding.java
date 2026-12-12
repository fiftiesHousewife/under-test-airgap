package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The settings that hold a system's address: those the system names, or else each key in the application's Spring
// settings files, application.properties and application-<profile>.yml and the like, whose value, as the start saw it,
// holds one of its addresses or is the host of one: spring.datasource.url=${POSTGRES_URL:jdbc:postgresql://...}, with
// POSTGRES_URL set in the start's environment or not, or tenant.host=${DB_HOST} with DB_HOST the host. Where no file
// holds one, an environment variable that does, read as the setting Spring binds it to: SPRING_DATASOURCE_URL as
// spring.datasource.url.
public final class SettingHolding {

    private static final Pattern LINES = Pattern.compile("\\R");
    private static final List<String> EXTENSIONS = Arrays.asList(".properties", ".yml", ".yaml");
    private static final String STEM = "application";
    private static final Pattern PROPERTY = Pattern.compile("^\\s*([^#!=:\\s][^=:\\s]*)\\s*[=:]\\s*(.*)$");
    private static final Pattern QUOTED = Pattern.compile("^(\"|').*\\1$");
    private static final Pattern YAML_ENTRY = Pattern.compile("^(\\s*)([\\w.\\-\\[\\]]+):\\s*(.*)$");

    private SettingHolding() {
    }

    // Whether the file at this path is Spring's settings: application.properties, or application-<profile>.yml and
    // the like
    public static boolean isSpringSettings(final String path) {
        final String name = path.substring(path.lastIndexOf('/') + 1);
        final String stem = EXTENSIONS.stream().filter(name::endsWith).findFirst()
                .map(extension -> name.substring(0, name.length() - extension.length())).orElse("");
        return STEM.equals(stem) || stem.startsWith(STEM + "-") && stem.length() > STEM.length() + 1;
    }

    // Each setting that holds part of one of the system's addresses, with its value as the start saw it, placeholders
    // filled from the start's environment: the settings the system names, or else those found in the files
    public static Map<String, String> of(final ExternalSystem system, final List<Resource> files,
            final Map<String, String> environment) {
        final Map<String, String> found = new LinkedHashMap<>();
        if (!system.getSettings().isEmpty()) {
            system.getSettings().forEach(name -> found.put(name, ""));
            return found;
        }
        files.stream().flatMap(file -> entriesOf(file).stream())
                .map(entry -> new String[] {entry[0], Placeholders.filled(entry[1], environment)})
                .filter(entry -> holdsAnAddress(entry[1], system))
                .forEach(entry -> found.putIfAbsent(entry[0], entry[1]));
        if (found.isEmpty()) {
            environment.forEach((name, value) -> {
                if (isSettingName(name) && holdsAnAddress(value, system)) {
                    found.put(name.toLowerCase(Locale.ROOT).replace('_', '.'), value);
                }
            });
        }
        return found;
    }

    // Whether an environment variable's name is a setting's as Spring binds it: capital letters, digits and
    // underscores, with an underscore after the first letter
    static boolean isSettingName(final String name) {
        return name.indexOf('_') > 0 && Character.isUpperCase(name.charAt(0)) && name.chars()
                .allMatch(SettingHolding::isInSettingName);
    }

    private static boolean isInSettingName(final int character) {
        return character == '_' || Character.isDigit(character) || character >= 'A' && character <= 'Z';
    }

    private static List<String[]> entriesOf(final Resource file) {
        return file.getName().endsWith(".properties") ? properties(file.getText()) : yaml(file.getText());
    }

    // Whether the value holds a whole address of the system, or is the host of one
    static boolean holdsAnAddress(final String value, final ExternalSystem system) {
        return system.getAddresses().stream().anyMatch(value::contains) || RedirectedSettings.isHostOf(system, value);
    }

    // Each key and value of a properties file, as {key, value}
    static List<String[]> properties(final String text) {
        return Arrays.stream(LINES.split(text))
                .map(PROPERTY::matcher)
                .filter(Matcher::matches)
                .map(property -> new String[] {property.group(1), property.group(2).trim()})
                .collect(Collectors.toList());
    }

    // Each scalar of a YAML file, its key the dotted path of the keys above it, as {key, value}
    static List<String[]> yaml(final String text) {
        final List<String[]> entries = new ArrayList<>();
        final YamlPath path = new YamlPath();
        for (final String line : LINES.split(text)) {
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
