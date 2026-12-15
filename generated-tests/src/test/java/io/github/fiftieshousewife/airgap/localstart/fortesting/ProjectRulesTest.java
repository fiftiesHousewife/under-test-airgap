package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The project's own dialect rules, named in airgap's driver's URL so the component runs the statements they skip or
// rewrite as the local start did, from a module's folder as well as the root's
class ProjectRulesTest {

    @Test
    void namesTheProjectsOwnRulesFromTheModuleTheTestsRunIn(@TempDir final Path root) throws IOException {
        TextFiles.write(new File(root.toFile(), "testing/airgap-dialects/postgresql/skips.txt"), "# skipped\n");
        final TestSettings settings = TestSettings.builder().fixtures(Fixtures.of(root.toFile(), null))
                .folder(new File(root.toFile(), "build/loop"))
                .rules(new ProjectRules(root.toFile(), new File(root.toFile(), "service"))).build()
                .add(Systems.database("orders", "h2-in-dialect"), Collections.singletonMap("orders.url", ""));

        assertThat(settings.settings().get("orders.url")[0])
                .isEqualTo("jdbc:airgap:postgresql:orders;rules=../testing/airgap-dialects/postgresql");
    }

    @Test
    void namesNoRulesForADialectTheProjectKeepsNoneFor(@TempDir final Path root) {
        assertThat(ProjectRules.option(new ProjectRules(root.toFile(), root.toFile()), "oracle")).isEmpty();
    }
}
