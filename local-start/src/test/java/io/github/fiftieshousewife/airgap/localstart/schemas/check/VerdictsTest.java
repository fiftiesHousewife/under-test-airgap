package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A statement the stand-in skipped rather than gave H2, or a call a stub answered, is neither compiled nor rejected:
// the verdict counts it apart and says why, or which procedure, so neither passes for a statement H2 compiled.
class VerdictsTest {

    @Test
    void countsASkippedStatementOrAStubbedCallApartAndSaysWhy(@TempDir final Path folder) throws IOException {
        final Checked checked = new Checked(new File("s.sql"), Arrays.asList("2.5.252", "a\t0\t",
                "b\tskipped\tskipped by ^SET NOCOUNT", "c\t42122\tmissing", "d\tstubbed\tbilling.post"));
        new Verdicts(folder.toFile()).add("orders-db", checked, Recorded.of(Collections.<String>emptyList(), null));
        final String written = new String(Files.readAllBytes(folder.resolve(Verdicts.FILE)), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(checked.getSkipped()).containsExactly("b"),
                () -> assertThat(checked.getRejected()).containsExactly("c"),
                () -> assertThat(checked.codeOf("b")).isZero(),
                () -> assertThat(checked.codeOf("d")).isZero(),
                () -> assertThat(written).contains("\"judged\":4,\"compiled\":1,\"skipped\":1,\"stubbed\":1"),
                () -> assertThat(written).contains("\"verdict\":\"stubbed\",\"procedure\":\"billing.post\""),
                () -> assertThat(written).contains("\"id\":\"b\",\"sql\":\"\",\"caller\":\"(unknown)\","
                        + "\"compiled\":false,\"verdict\":\"skipped\",\"why\":\"skipped by ^SET NOCOUNT\""));
    }
}
