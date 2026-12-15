package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each type is built by the library the agent said reads it, or by the first one there (Jackson first) if it named
// none or one that isn't on the class path; one line is written for each type an answer was built for.
class BuiltAnswersTest {

    // A builder that answers with its own name
    private static TypeAnswers named(final String name) {
        return ignoredType -> new String[] {"application/json", "\"" + name + "\""};
    }

    private static Map<String, TypeAnswers> builders(final String... names) {
        final Map<String, TypeAnswers> builders = new LinkedHashMap<>();
        Arrays.stream(names).forEach(name -> builders.put(name, named(name)));
        return builders;
    }

    @Test
    void buildsWithTheLibraryTheAgentNamedOrElseTheFirst() {
        final Map<String, TypeAnswers> both = builders("jackson", "gson");
        assertAll(
                () -> assertThat(BuiltAnswers.answer(both, "gson", "com.example.Rate")[1]).isEqualTo("\"gson\""),
                () -> assertThat(BuiltAnswers.answer(both, "", "com.example.Rate")[1]).isEqualTo("\"jackson\""),
                () -> assertThat(BuiltAnswers.answer(builders("gson"), "jackson", "com.example.Rate")[1])
                        .as("named, but not on the class path").isEqualTo("\"gson\""),
                () -> assertThat(BuiltAnswers.answer(builders(), "gson", "com.example.Rate")).isEmpty());
    }

    @Test
    void writesOneLineForEachTypeItBuiltAnAnswerForUnderItsWholeRequest(@TempDir final Path folder)
            throws IOException {
        final Path types = Files.write(folder.resolve("types.txt"), Arrays.asList(
                "gson\t" + GsonShapes.Rates.class.getName(), "com.example.NoSuchClass", "java.lang.String"),
                StandardCharsets.UTF_8);
        BuiltAnswers.main(types.toString(), folder.resolve("answers.jsonl").toString());
        final List<String> lines = Files.readAllLines(folder.resolve("answers.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines).hasSize(2),
                () -> assertThat(lines.get(0)).startsWith("{\"type\":\"gson\\u0009" + GsonShapes.Rates.class.getName())
                        .contains("\\\"issued_by\\\":\\\"issued_by\\\""),
                () -> assertThat(lines.get(1)).contains("\"content_type\":\"text/plain\""));
    }
}
