package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RulesOrderTest {

    private static final String ROWS = "io/github/fiftieshousewife/airgap/testbench/explore/paths/fixture/rows/";

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Apply, (Ljava/lang/String;)Ljava/util/List;",
        "Lend, (Ljava/lang/String;)Ljava/util/List;",
        "SharedCheck, (Ljava/lang/String;)Ljava/util/List;",
        "Either, (Ljava/lang/String;)Ljava/util/List;",
        "Nested, (Ljava/lang/String;)Ljava/util/List;",
        "Assembled, (Ljava/lang/String;)Ljava/lang/Object;"
    })
    @DisplayName("A handler's rules file is the same whatever order the application's classes are listed in")
    void writesTheSameRulesWhateverTheClassOrder(final String handler, final String descriptor,
            @TempDir final Path folder) throws IOException {
        assertThat(written(WalkFixtures.reversed(), handler + " " + descriptor, folder.resolve("reversed.json")))
                .isEqualTo(written(WalkFixtures.walker(), handler + " " + descriptor, folder.resolve("listed.json")));
    }

    private static String written(final Walker walker, final String handler, final Path file) throws IOException {
        final String[] named = handler.split(" ");
        final List<PathTo> paths = walker.paths(ROWS + named[0], "create", named[1]);
        final RowRules rows = new RowRules(walker);
        final List<Rule> rules = new ArrayList<>(new RuleReading(walker).of(paths));
        rules.addAll(rows.of(paths, null));
        RulesFile.write(file, named[0], new RulesFile.Found(rules, Collections.emptyList(), walker.bounds()));
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
