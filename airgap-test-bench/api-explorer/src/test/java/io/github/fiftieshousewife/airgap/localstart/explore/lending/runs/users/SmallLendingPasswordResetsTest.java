package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.users;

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

// A reset whose key the application made, held in its memory and mailed in a link: with the loop's mail stand-in
// as its mail server, the forgotten password's request is made, and the reset is sent the key the link gives
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingPasswordResetsTest {

    @Test
    void sendsTheResetTheKeyTheMailedLinkGives(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        final Map<String, Next> ended = CreatesOnLending.run(lending, folder);
        assertAll(
                () -> assertThat(ended.get("POST /api/account/reset-password/init")).extracting(Next::getStep)
                        .isEqualTo(Next.Step.SUCCEEDED),
                () -> assertThat(ended.get("POST /api/account/reset-password/finish"))
                        .as("the tries: %s", lending.served()).extracting(Next::getStep)
                        .isEqualTo(Next.Step.SUCCEEDED));
    }
}
