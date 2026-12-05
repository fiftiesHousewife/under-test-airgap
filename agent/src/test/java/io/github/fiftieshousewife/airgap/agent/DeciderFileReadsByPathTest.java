package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A file: entry with a path from the build's root allows a read of that one file, in the settings and in a test's own
// allowance alike, and no other file of the same name.
class DeciderFileReadsByPathTest {

    private static final String ENTRY = "file:config/application-local.properties";

    private final RecordedCalls recorded = new RecordedCalls();

    private static Target file(final Path root, final String path) {
        return Target.ofFile(root.resolve(path).toString());
    }

    @Test
    void allowsTheOneFileAtThatPathUnderTheRoot(@TempDir final Path root) {
        final Decider decider = recorded.decider("root=" + root + ";allow=" + ENTRY);
        final Decider plain = recorded.decider("root=" + root);
        final CallContext test = new CallContext("a test", new Allowlist(Collections.singletonList(ENTRY)));
        assertAll(
                () -> assertThat(decider.decide(Kind.FILE_READ, file(root, "config/application-local.properties"),
                        CallContext.NONE)).isNull(),
                () -> assertThat(decider.decide(Kind.FILE_READ, file(root, "other/application-local.properties"),
                        CallContext.NONE)).isNotNull(),
                () -> assertThat(decider.decide(Kind.FILE_READ, file(root.resolveSibling("elsewhere"),
                        "config/application-local.properties"), CallContext.NONE)).isNotNull(),
                () -> assertThat(plain.decide(Kind.FILE_READ, file(root, "config/application-local.properties"),
                        test)).isNull());
    }
}
