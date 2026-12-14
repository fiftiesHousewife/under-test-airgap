package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// With two-factor login on, every create but the two-factor routes is denied until it carries the access token: the
// code is requested, read from the text of the mail the stand-in took, validated for the token, and the token sent
// in the header the filter reads on every later request, so the creates behind it are made
@Tag("no-sandbox")
@Timeout(180)
class SmallLendingTwoFactorTest {

    @Test
    void logsInWithTheMailedCodeAndMakesTheCreatesBehindIt(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending().withTwoFactor();
        final Map<String, Next> ended = CreatesOnLending.run(lending, folder);
        assertAll(
                () -> assertThat(ended.get("POST /api/twofactor")).as("ended: %s", ended.get("POST /api/twofactor")
                        .getText()).extracting(Next::getStep)
                        .isEqualTo(Next.Step.MADE),
                () -> assertThat(ended.get("POST /api/twofactor/validate")).as("ended: %s",
                        ended.get("POST /api/twofactor/validate").getText())
                        .extracting(Next::getStep).isEqualTo(Next.Step.MADE),
                () -> assertThat(ended.get("POST /api/clients")).as("the tries: %s", lending.served())
                        .extracting(Next::getStep).isEqualTo(Next.Step.MADE));
    }
}
