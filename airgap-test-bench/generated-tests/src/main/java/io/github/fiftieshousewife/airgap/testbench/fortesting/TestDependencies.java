package io.github.fiftieshousewife.airgap.testbench.fortesting;

import io.github.fiftieshousewife.airgap.testbench.behaviourtests.support.MailedLoginType;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Properties;

// The test dependencies the component written for testing needs, as group:artifact:version, at the versions local
// start was built with: airgap-h2 and H2 where a setting names airgap's driver, the mail stand-in where one holds a
// mail stand-in's address or the tests log in by a mailed code, as MailedLogin reads it from its KeptMail, H2 where one
// names H2 itself, and Playwright where the explorer's behaviours are written as tests.
final class TestDependencies {

    private static final String FILE = "airgap-test-dependencies.properties";
    private static final String AIRGAPS_DRIVER = "jdbc:airgap:";
    private static final String H2 = "jdbc:h2:";
    private static final String MAIL = "smtp://";

    private TestDependencies() {
    }

    // settings: each stand-in setting's values; tests: the path of each of the behaviours' tests and support files
    // written; migrates: whether a stand-in database is made by Liquibase from a changelog fixture
    static List<String> neededBy(final Collection<String[]> settings, final Collection<String> tests,
            final boolean migrates) throws IOException {
        final Properties versions = versions();
        final List<String> needed = forDatabases(settings, versions, tests.stream()
                .anyMatch(path -> path.endsWith("/" + MailedLoginType.NAME + ".java")));
        if (migrates) {
            needed.add(versions.getProperty("liquibase"));
        }
        if (!tests.isEmpty()) {
            needed.add(versions.getProperty("restassured"));
            needed.add(versions.getProperty("restassured-json-path"));
        }
        return needed;
    }

    // airgap-h2 where a setting names its driver, the mail stand-in where one names a mail stand-in or the tests read
    // mail, and H2 where a setting names airgap's driver or H2 itself
    private static List<String> forDatabases(final Collection<String[]> settings, final Properties versions,
            final boolean readsMail) {
        final List<String> needed = new ArrayList<>();
        final boolean airgapsDriver = anyHolds(settings, AIRGAPS_DRIVER);
        addIf(airgapsDriver, versions.getProperty("airgap-h2"), needed);
        addIf(readsMail || anyHolds(settings, MAIL), versions.getProperty("mail-stand-in"), needed);
        addIf(airgapsDriver || anyHolds(settings, H2), versions.getProperty("h2"), needed);
        return needed;
    }

    private static void addIf(final boolean wanted, final String dependency, final List<String> needed) {
        if (wanted) {
            needed.add(dependency);
        }
    }

    private static boolean anyHolds(final Collection<String[]> settings, final String text) {
        return settings.stream().flatMap(Arrays::stream).anyMatch(value -> value != null && value.contains(text));
    }

    private static Properties versions() throws IOException {
        final Properties read = new Properties();
        try (InputStream in = TestDependencies.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IOException(FILE + " is missing from the test bench's own jar");
            }
            read.load(in);
        }
        return read;
    }
}
