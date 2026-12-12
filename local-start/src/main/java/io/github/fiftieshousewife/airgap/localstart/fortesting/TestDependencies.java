package io.github.fiftieshousewife.airgap.localstart.fortesting;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Properties;

// The test dependencies the component written for testing needs, as group:artifact:version, at the versions local
// start was built with: airgap's stand-ins and H2 where a setting names airgap's driver, H2 where one names H2
// itself, and Playwright where the explorer's behaviours are written as tests.
final class TestDependencies {

    private static final String FILE = "airgap-test-dependencies.properties";
    private static final String AIRGAPS_DRIVER = "jdbc:airgap:";
    private static final String H2 = "jdbc:h2:";

    private TestDependencies() {
    }

    // settings: each stand-in setting's values; withBehaviourTests: whether the behaviours' tests are written;
    // migrates: whether a stand-in database is made by Liquibase from a changelog fixture
    static List<String> neededBy(final Collection<String[]> settings, final boolean withBehaviourTests,
            final boolean migrates) throws IOException {
        final Properties versions = versions();
        final List<String> needed = forDatabases(settings, versions);
        if (migrates) {
            needed.add(versions.getProperty("liquibase"));
        }
        if (withBehaviourTests) {
            needed.add(versions.getProperty("restassured"));
            needed.add(versions.getProperty("restassured-json-path"));
            needed.add(versions.getProperty("assertj"));
        }
        return needed;
    }

    // airgap's stand-ins where a setting names its driver, and H2 where one names it or H2 itself
    private static List<String> forDatabases(final Collection<String[]> settings, final Properties versions) {
        final List<String> needed = new ArrayList<>();
        if (anyHolds(settings, AIRGAPS_DRIVER)) {
            needed.add(versions.getProperty("stand-ins"));
        }
        if (anyHolds(settings, AIRGAPS_DRIVER) || anyHolds(settings, H2)) {
            needed.add(versions.getProperty("h2"));
        }
        return needed;
    }

    private static boolean anyHolds(final Collection<String[]> settings, final String text) {
        return settings.stream().flatMap(Arrays::stream).anyMatch(value -> value != null && value.contains(text));
    }

    private static Properties versions() throws IOException {
        final Properties read = new Properties();
        try (InputStream in = TestDependencies.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IOException(FILE + " is missing from local start's own jar");
            }
            read.load(in);
        }
        return read;
    }
}
