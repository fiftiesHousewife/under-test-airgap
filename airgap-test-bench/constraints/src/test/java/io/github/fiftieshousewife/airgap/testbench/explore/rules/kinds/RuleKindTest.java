package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleKindTest {

    private static final Path TEST_BENCH = Paths.get("..");
    private static final Pattern DESCRIPTION = Pattern.compile("\"What the rule is about: ([^\"]*) and the like\\.\"");
    private static final Pattern KEYWORD_WRITTEN = Pattern.compile(
            "keyword\\(\"(\\w+)\"\\)|(?:KEYWORD|NOT_TAKEN|SAME_AS) = \"(\\w+)\"");
    private static final Pattern ASIDE = Pattern.compile(" \\([^)]*\\)");
    private static final Pattern LIST = Pattern.compile(", ");

    private static List<String> described() throws IOException {
        final String schema = new String(Files.readAllBytes(TEST_BENCH.resolve(
                "../schema/airgap-explore-sources.schema.json")), StandardCharsets.UTF_8);
        final Matcher found = DESCRIPTION.matcher(schema);
        return found.find() ? LIST.splitAsStream(ASIDE.matcher(found.group(1)).replaceAll(""))
                .collect(Collectors.toList()) : List.of();
    }

    private static Set<String> written() throws IOException {
        try (Stream<Path> files = Files.walk(TEST_BENCH)) {
            return files.filter(file -> file.toString().endsWith(".java") && file.toString().contains("src/main"))
                    .flatMap(RuleKindTest::keywordsIn)
                    .collect(Collectors.toSet());
        }
    }

    private static Stream<String> keywordsIn(final Path file) {
        try {
            final Matcher found = KEYWORD_WRITTEN.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            final Stream.Builder<String> keywords = Stream.builder();
            while (found.find()) {
                keywords.add(found.group(1) == null ? found.group(2) : found.group(1));
            }
            return keywords.build();
        } catch (IOException unreadable) {
            throw new IllegalStateException(unreadable);
        }
    }

    @Test
    @DisplayName("Each keyword the rules line describes, and each a reader writes, has a constant of its own")
    void holdsEveryKeywordDescribedOrWritten() throws IOException {
        assertThat(Stream.concat(described().stream(), written().stream()).map(RuleKind::of))
                .isNotEmpty()
                .doesNotContain(RuleKind.OTHER);
    }

    @Test
    @DisplayName("A keyword no constant holds is found as other")
    void findsAnUnknownKeywordAsOther() {
        assertThat(RuleKind.of("misspelt")).isEqualTo(RuleKind.OTHER);
    }
}
