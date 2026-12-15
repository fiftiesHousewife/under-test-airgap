package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// An endpoint's outcome against its approved one: only losing a 2xx, or making a row in another table, fails
class ApprovedOutcomesTest {

    private static final String OFFICES = "POST /api/offices";

    @Test
    void anEndpointWithNoApprovedOutcomeIsNew(@TempDir final Path folder) throws IOException {
        assertThat(new ApprovedOutcomes(folder.toFile()).compare(succeeded("m_office"))).isEqualTo(Verdict.NEW);
    }

    @Test
    void comparesWithTheOutcomeApproved(@TempDir final Path folder) throws IOException {
        final ApprovedOutcomes approved = new ApprovedOutcomes(folder.toFile());
        approved.approve(succeeded("m_office"));
        assertAll(() -> assertThat(approved.compare(succeeded("m_office"))).isEqualTo(Verdict.SAME),
                () -> assertThat(approved.compare(stopped())).isEqualTo(Verdict.LOST),
                () -> assertThat(approved.compare(succeeded("m_branch"))).isEqualTo(Verdict.CHANGED),
                () -> assertThat(folder.resolve("post-api-offices.json")).isRegularFile());
    }

    @Test
    void anEndpointThatNewlySucceedsIsAGainThatPasses(@TempDir final Path folder) throws IOException {
        final ApprovedOutcomes approved = new ApprovedOutcomes(folder.toFile());
        approved.approve(stopped());
        final Verdict verdict = approved.compare(succeeded("m_office"));
        assertAll(() -> assertThat(verdict).isEqualTo(Verdict.GAINED),
                () -> assertThat(verdict.passes()).isTrue(), () -> assertThat(Verdict.LOST.passes()).isFalse());
    }

    // An endpoint runs from each stage in turn until it succeeds: a stop below its approved stage waits, a success
    // from a later stage is a loss, and from an earlier one a gain
    @Test
    void judgesTheStageAnEndpointSucceededFrom() {
        final EndpointOutcome atOne = succeeded("m_office").toBuilder().stage(1).build();
        assertAll(() -> assertThat(Verdict.of(atOne, stopped())).isEqualTo(Verdict.WAITING),
                () -> assertThat(Verdict.of(atOne, stopped().toBuilder().stage(1).build())).isEqualTo(Verdict.LOST),
                () -> assertThat(Verdict.of(succeeded("m_office"), atOne)).isEqualTo(Verdict.LOST),
                () -> assertThat(Verdict.of(atOne, succeeded("m_office"))).isEqualTo(Verdict.GAINED),
                () -> assertThat(Verdict.WAITING.passes()).isTrue());
    }

    @Test
    void namesAnEndpointsFolderWithItsLettersAndDigitsOnly() {
        assertThat(EndpointFolders.name("POST /api/loans/{loanId}/charges")).isEqualTo("post-api-loans-loanid-charges");
    }

    private static EndpointOutcome succeeded(final String table) {
        return EndpointOutcome.builder().endpoint(OFFICES).ended("succeeded").table(table).tries(1).build();
    }

    private static EndpointOutcome stopped() {
        return EndpointOutcome.builder().endpoint(OFFICES).ended("stopped").table("").tries(4).build();
    }
}
