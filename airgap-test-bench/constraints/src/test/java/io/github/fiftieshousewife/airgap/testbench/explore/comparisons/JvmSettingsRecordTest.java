package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.JvmState;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JvmSettingsRecordTest {

    private static final Condition PROPERTY_SET = new Condition("!=", CallTo.builder()
            .owner("java/lang/System")
            .name("getProperty")
            .descriptor("(Ljava/lang/String;)Ljava/lang/String;")
            .arguments(Collections.singletonList(new Const("user.language")))
            .build(), new Const(null));

    private static final Condition TOKEN_SET = new Condition("!=", CallTo.builder()
            .owner("java/lang/System")
            .name("getProperty")
            .descriptor("(Ljava/lang/String;)Ljava/lang/String;")
            .arguments(Collections.singletonList(new Const("app.token")))
            .build(), new Const(null));

    @TempDir
    Path folder;

    private static String locale(final JvmState state) {
        return String.valueOf(state.applied(new Condition("!=", CallTo.builder()
                .owner("java/util/Locale")
                .name("getDefault")
                .descriptor("()Ljava/util/Locale;")
                .arguments(Collections.emptyList())
                .build(), new Const(null))).getLeft());
    }

    @Test
    @DisplayName("The settings the agent last wrote are read, and none where it wrote none")
    void readsTheLastSettingsWritten() throws IOException {
        final File none = folder.resolve("none").toFile();
        Files.write(folder.resolve(JvmSettingsRecord.FILE), Arrays.asList(
                "{\"id\":\"a\",\"locale\":\"en-US\",\"properties\":[]}",
                "{\"id\":\"b\",\"locale\":\"fr-FR\",\"properties\":[{\"name\":\"user.language\",\"value\":\"fr\"},"
                        + "{\"name\":\"app.token\",\"hidden\":true}]}"),
                StandardCharsets.UTF_8);
        final JvmState read = JvmSettingsRecord.latest(folder.toFile());
        assertAll(
                () -> assertThat(locale(read)).isEqualTo("Locale.forLanguageTag(\"fr-FR\")"),
                () -> assertThat(String.valueOf(read.applied(PROPERTY_SET).getLeft())).isEqualTo("\"fr\""),
                () -> assertThat(String.valueOf(read.applied(TOKEN_SET).getLeft())).startsWith("?"),
                () -> assertThat(locale(JvmSettingsRecord.latest(none))).startsWith("?"));
    }
}
