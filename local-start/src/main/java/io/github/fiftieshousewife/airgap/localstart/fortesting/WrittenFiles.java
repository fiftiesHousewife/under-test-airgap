package io.github.fiftieshousewife.airgap.localstart.fortesting;

import java.io.File;
import java.util.Arrays;
import java.util.List;

// What each file the loop writes for testing is, for its console row: what it is first, then its name, without the
// folders, which the list's heading names; a database's fixture keeps the database's folder, as there is one each.
final class WrittenFiles {

    private static final List<String[]> WHAT = Arrays.asList(
            new String[] {ForTestingSource.SUFFIX + ".java", "the application for testing"},
            new String[] {ChangelogsSource.NAME + ".java", "the runner of the databases' changelogs"},
            new String[] {RunningType.NAME + ".java", "the started application, reset before each test class"},
            new String[] {StartedType.NAME + ".java", "the listener that keeps the application's context"},
            new String[] {ForTestingSource.STAND_INS, "the stand-ins' settings"},
            new String[] {"spring.factories", "the listener that keeps the application's context"},
            new String[] {RedirectedSettings.FILE, "where the database connections go"},
            new String[] {ForTesting.DEPENDENCIES, "the tests' dependencies"},
            new String[] {"stubs.txt", "a database's procedure stubs"},
            new String[] {".sql", "a database's schema and rows"},
            new String[] {".xml", "a database's schema and rows"});

    private WrittenFiles() {
    }

    static String shown(final File file) {
        final String name = file.getName();
        final String[] what = WHAT.stream().filter(each -> name.endsWith(each[0])).findFirst()
                .orElse(new String[] {"", "a file"});
        final File folder = file.getParentFile();
        return what[1] + ": " + (what[1].startsWith("a database's") && folder != null
                ? folder.getName() + "/" + name : name);
    }
}
