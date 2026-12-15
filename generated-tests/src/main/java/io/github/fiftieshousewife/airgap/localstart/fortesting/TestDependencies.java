package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.MailedLoginType;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Properties;

// The test dependencies the component written for testing needs, as group:artifact:version, at the versions local
// start was built with: airgap's stand-ins and H2 where a setting names airgap's driver, the stand-ins where one holds
// a mail stand-in's address or the tests log in by a mailed code, as MailedLogin reads it from the stand-ins' KeptMail,
// H2 where one names H2 itself, and Playwright where the explorer's behaviours are written as tests.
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

    // airgap's stand-ins where a setting names its driver or a mail stand-in, or the tests read mail, and H2 where a
    // setting names airgap's driver or H2 itself
    private static List<String> forDatabases(final Collection<String[]> settings, final Properties versions,
            final boolean readsMail) {
        final List<String> needed = new ArrayList<>();
        if (needsStandIns(settings, readsMail)) {
            needed.add(versions.getProperty("stand-ins"));
        }
        if (anyHolds(settings, AIRGAPS_DRIVER) || anyHolds(settings, H2)) {
            needed.add(versions.getProperty("h2"));
        }
        return needed;
    }

    private static boolean needsStandIns(final Collection<String[]> settings, final boolean readsMail) {
        return readsMail || anyHolds(settings, AIRGAPS_DRIVER) || anyHolds(settings, MAIL);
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
