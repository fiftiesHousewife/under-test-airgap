package io.github.fiftieshousewife.airgap.localstart.playwright;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The explorer's behaviours as a JUnit test class that sends each request again with Playwright's request API, in the
 * order the explorer sent them, through one request context that keeps cookies, and checks its status and where it
 * ended. A value the explore settings give, such as a login's password, is read from a system property named
 * {@code airgap.value.<field>}, never written. The base address is {@code airgap.base}, else the explorer's. The test
 * class and its file in the loop's folder are named {@link #CLASS}.
 */
public final class PlaywrightTests {

    public static final String CLASS = "ApplicationBehavioursTest";

    private PlaywrightTests() {
    }

    /**
     * @param behaviours the explorer's behaviours file
     * @param base the address the explorer sent them to
     * @param into the folder to write the test's source in
     * @return the source written; null if there were no behaviours
     * @throws IOException if a file can't be read or written
     */
    public static File write(final File behaviours, final String base, final File into) throws IOException {
        final List<?> each = behavioursIn(behaviours);
        if (each.isEmpty()) {
            return null;
        }
        final File file = new File(into, CLASS + ".java");
        TextFiles.write(file, withTests(TestSource.head(base), each));
        return file;
    }

    /**
     * @param behaviours the explorer's behaviours file
     * @param base the address the explorer sent them to, whose path the launched application's address keeps
     * @param main the application's main class, beside which {@code <Application>ForTesting} is
     * @return the source of the test class, in the main class's package, which launches the application through
     *     {@code <Application>ForTesting}; null if there were no behaviours
     * @throws IOException if the behaviours can't be read
     */
    public static String launching(final File behaviours, final String base, final String main) throws IOException {
        final List<?> each = behavioursIn(behaviours);
        return each.isEmpty() ? null : withTests(LaunchingHead.of(base, main), each);
    }

    private static List<?> behavioursIn(final File behaviours) throws IOException {
        if (!behaviours.isFile()) {
            return Collections.emptyList();
        }
        return Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)), behaviours.getName()),
                "behaviours");
    }

    private static String withTests(final String head, final List<?> each) {
        final StringBuilder source = new StringBuilder(head);
        for (int at = 0; at < each.size(); at++) {
            source.append(TestSource.test(at + 1, (Map<?, ?>) each.get(at)));
        }
        return source.append("}\n").toString();
    }
}
