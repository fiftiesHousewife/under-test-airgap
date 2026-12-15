package io.github.fiftieshousewife.airgap.dialects.lexing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Each case in lex/<dialect>/, shaped by that dialect's rules, holds: a statement as an application sends it (== sql),
// and the shape it gets with its placeholders' kinds (== shape, == placeholders), or why it is dropped (== dropped).
class LexCasesTest {

    @TestFactory
    Stream<DynamicTest> eachStatementGetsTheShapeItsCaseSays() throws IOException, URISyntaxException {
        final Path folder = Paths.get(LexCasesTest.class.getResource("/lex").toURI());
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> file.toString().endsWith(".lex")).sorted().collect(Collectors.toList())
                    .stream().map(file -> DynamicTest.dynamicTest(folder.relativize(file).toString(), () -> {
                        final Map<String, String> sections = sections(file);
                        final LexerRules rules = LexerRules.named(folder.relativize(file).getName(0).toString());
                        assertThat(shaped(Literals.shape(sections.get("sql"), rules))).isEqualTo(expected(sections));
                    }));
        }
    }

    private static String shaped(final Shape shape) {
        return shape.getDropped() != null ? "dropped: " + shape.getDropped()
                : shape.getText() + "\n" + String.join(" ", shape.getPlaceholders());
    }

    private static String expected(final Map<String, String> sections) {
        return sections.containsKey("dropped") ? "dropped: " + sections.get("dropped")
                : sections.get("shape") + "\n" + sections.getOrDefault("placeholders", "");
    }

    private static Map<String, String> sections(final Path file) throws IOException {
        final Map<String, String> sections = new LinkedHashMap<>();
        String section = null;
        final List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (final String line : lines) {
            if (line.startsWith("== ")) {
                section = line.substring(3).trim();
                sections.put(section, "");
            } else if (section != null) {
                sections.put(section, joined(sections.get(section), line));
            }
        }
        sections.replaceAll((ignoredName, text) -> text.trim());
        return sections;
    }

    private static String joined(final String sofar, final String line) {
        return sofar.isEmpty() ? line : sofar + "\n" + line;
    }
}
