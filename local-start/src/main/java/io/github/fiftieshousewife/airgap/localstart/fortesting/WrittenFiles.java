package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings.RedirectedSettings;
import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// What each file the loop writes for testing is, for its console row: what it is first, then its name, without the
// folders, which the list's heading names; a database's fixture keeps the database's folder, as there is one each.
// Each is found by the end of its name, the first that fits in the order below.
final class WrittenFiles {

    private static final String A_DATABASES = "a database's";
    private static final Map<String, String> WHAT = whatByEnding();

    private WrittenFiles() {
    }

    private static Map<String, String> whatByEnding() {
        final Map<String, String> what = new LinkedHashMap<>();
        what.put(ForTestingSource.SUFFIX + ".java", "the application for testing");
        what.put(ChangelogsSource.NAME + ".java", "the runner of the databases' changelogs");
        what.put(RunningType.NAME + ".java", "the started application, reset before each test class");
        what.put(ApplicationOutput.NAME + ".java", "where the application's console output goes in the tests");
        what.put(StartedType.NAME + ".java", "the listener that keeps the application's context");
        what.put(ForTestingSource.STAND_INS, "the stand-ins' settings");
        what.put("spring.factories", "the listener that keeps the application's context");
        what.put(RedirectedSettings.FILE, "where the database connections go");
        what.put(ForTesting.DEPENDENCIES, "the tests' dependencies");
        what.put("stubs.txt", A_DATABASES + " procedure stubs");
        what.put(".sql", A_DATABASES + " schema and rows");
        what.put(".xml", A_DATABASES + " schema and rows");
        return Collections.unmodifiableMap(what);
    }

    static String shown(final File file) {
        final String name = file.getName();
        final String what = WHAT.entrySet().stream().filter(each -> name.endsWith(each.getKey()))
                .map(Map.Entry::getValue).findFirst().orElse("a file");
        final File folder = file.getParentFile();
        return what + ": " + (what.startsWith(A_DATABASES) && folder != null ? folder.getName() + "/" + name : name);
    }
}
