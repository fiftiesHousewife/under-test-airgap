package io.github.fiftieshousewife.airgap.dialects.jdbc;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

// The name and version the application's own driver gives for itself in its metadata, for the driver or data source a
// stand-in took the place of, from drivers.properties; none for a class it doesn't name, which leaves H2's own. The
// version is the one in the driver's jar, or else the major and minor version the driver gives.
final class DriverName {

    static final DriverName NONE = new DriverName(null, "0.0");
    private static final Pattern VERSION = Pattern.compile("\\d+(\\.\\d+)*+.*");
    private static final Properties BY_CLASS = names();

    private final String name;
    private final String version;

    private DriverName(final String name, final String version) {
        this.name = name;
        this.version = version;
    }

    static DriverName of(final Object driver) {
        final String pattern = driver == null ? null : BY_CLASS.getProperty(driver.getClass().getName());
        if (pattern == null) {
            return NONE;
        }
        final String version = versionOf(driver);
        final String[] parts = (version + ".0.0").split("\\.");
        return new DriverName(pattern.replace("{major}", parts[0]).replace("{minor}", parts[1]), version);
    }

    // What the metadata answers for the driver, by method name; nothing when the driver isn't named
    Map<String, Object> answers() {
        if (name == null) {
            return Collections.emptyMap();
        }
        final String[] parts = (version + ".0.0").split("\\.");
        final Map<String, Object> answers = new HashMap<>();
        answers.put("getDriverName", name);
        answers.put("getDriverVersion", version);
        answers.put("getDriverMajorVersion", Integer.parseInt(parts[0]));
        answers.put("getDriverMinorVersion", Integer.parseInt(parts[1]));
        return answers;
    }

    private static String versionOf(final Object driver) {
        final Package jar = driver.getClass().getPackage();
        final String version = jar == null ? null : jar.getImplementationVersion();
        return version != null && VERSION.matcher(version).matches() ? version : givenVersion(driver);
    }

    // The major and minor version a java.sql.Driver gives; 0.0 for a data source, which gives none
    private static String givenVersion(final Object driver) {
        try {
            return driver.getClass().getMethod("getMajorVersion").invoke(driver) + "."
                    + driver.getClass().getMethod("getMinorVersion").invoke(driver);
        } catch (ReflectiveOperationException none) {
            return "0.0";
        }
    }

    private static Properties names() {
        final Properties names = new Properties();
        try (InputStream in = DriverName.class.getResourceAsStream(
                "/io/github/fiftieshousewife/airgap/dialects/drivers.properties")) {
            names.load(in);
            return names;
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }
}
