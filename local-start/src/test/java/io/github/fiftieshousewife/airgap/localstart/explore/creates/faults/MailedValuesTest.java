package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A link's parameters in mailed messages give values to the names the code takes, before the code's own values, the
// newest message's first; a quoted-printable message is read decoded, and an HTML link's &amp; as &
class MailedValuesTest {

    private static final BiFunction<Fault, Set<String>, Set<String>> NONE_HELD =
            (ignoredFault, ignoredNames) -> Set.of();

    private static final BiFunction<Fault, Set<String>, Map<String, List<String>>> CODED =
            (ignoredFault, ignoredNames) -> Map.of("key", List.of("coded"));

    private static final String OLDER = "{\"message\": \"Subject: Activate\\n\\nhttp://shop.example.invalid/"
            + "activate?key=first%2B1\\n\"}";
    private static final String NEWER = "{\"message\": \"Content-Transfer-Encoding: quoted-printable\\n\\n"
            + "<a href=3D\\\"http://shop.example.invalid/reset?key=3Dsecond=\\n&amp;lang=3Den\\\">\\n\"}";

    @Test
    void offersTheNewestMailedValueFirstThenTheCodes(@TempDir final Path folder) throws IOException {
        final Path log = folder.resolve("stand-in-mail.jsonl");
        Files.write(log, List.of(OLDER, NEWER), StandardCharsets.UTF_8);
        final Map<String, List<String>> values = new MailedValues(CODED, NONE_HELD, log.toFile())
                .apply(null, Set.of("key", "lang"));
        assertAll(
                () -> assertThat(values.get("key")).containsExactly("second", "first+1", "coded"),
                () -> assertThat(values.get("lang")).containsExactly("en"));
    }

    @Test
    void offersOnlyTheCodesWhileNoMailWasTaken(@TempDir final Path folder) {
        assertThat(new MailedValues(CODED, NONE_HELD, folder.resolve("stand-in-mail.jsonl").toFile())
                .apply(null, Set.of("key")))
                .containsExactly(Map.entry("key", List.of("coded")));
    }
}
