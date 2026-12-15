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

    private static final String MADE_WITH_SQL = "SELECT * FROM m_office WHERE id <> 1"
            + " AND (hierarchy IS NULL OR hierarchy NOT LIKE '.%_.')";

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

    // An office create denied before the token, and a center whose office must be one under another: the office is
    // made through the API once the login is found, and the center under it, with no office made with SQL, which the
    // user may not act on
    @Test
    void makesTheRowsOfACreateDeniedBeforeTheLoginThroughTheApi(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending().withTwoFactor();
        final Map<String, Next> ended = CreatesOnLending.run(lending, folder);
        assertAll(
                () -> assertThat(ended.get("POST /api/offices")).as("ended: %s", ended.get("POST /api/offices"))
                        .extracting(Next::getStep).isEqualTo(Next.Step.MADE),
                () -> assertThat(lending.rows(MADE_WITH_SQL, "m_office")).isEmpty(),
                () -> assertThat(ended.get("POST /api/centers")).as("ended: %s", ended.get("POST /api/centers"))
                        .extracting(Next::getStep).isEqualTo(Next.Step.MADE));
    }
}
