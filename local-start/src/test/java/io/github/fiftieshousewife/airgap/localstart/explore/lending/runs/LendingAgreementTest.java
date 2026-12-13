package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.Agreement;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The small lending API checked against the application it stands for: each case changes a valid body of a create
// and is sent to both, and both must give the same status and say the same about the fields it is about, as each
// error's field and code, or say nothing about them, and, given the application's SQL record, show the same lookups
// of the case's values and the same tables reached (see AgreedSql). Run only when given the application, kept
// running: AIRGAP_AGREEMENT_URL, the address its paths start from; AIRGAP_AGREEMENT_HEADERS, headers to send as
// name=value;name=value; AIRGAP_AGREEMENT_BODIES, a folder holding a valid body for each create, named for its path,
// such as loanproducts.json; and AIRGAP_AGREEMENT_RECORD, the agent's SQL record of the application's run
@Tag("no-sandbox")
class LendingAgreementTest {

    @Test
    void saysWhatTheApplicationSaysAboutEachCasesFields(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String url = System.getenv("AIRGAP_AGREEMENT_URL");
        assumeTrue(url != null, "no application to check the small lending API against");
        final List<String> gaps = new ArrayList<>();
        try (Agreement agreement = Agreement.serving(new SmallLending(), folder, url)) {
            for (final Object create : (List<?>) cases().get("creates")) {
                gaps.addAll(agreement.gaps((Map<?, ?>) create));
            }
        }

        assertThat(gaps).as("where the small lending API and the application differ").isEmpty();
    }

    private static Map<?, ?> cases() throws IOException {
        return (Map<?, ?>) JsonText.parse(TestApplications.resource(LendingAgreementTest.class,
                "agreement-cases.json"));
    }
}
