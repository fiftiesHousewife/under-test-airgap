package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.CHECK;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.database;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.read;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.states;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import java.net.URISyntaxException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A try that failed on a member's check that it is active, the row its SQL found put in the state that passes it
class GuardStatesTest {

    @Test
    void setsTheRowTheTryFoundToTheValueThatPassesTheCheckOnce() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates states = states(connection);
            final boolean changed = states.test(failed(CHECK, read("m_member", "2")));
            final boolean again = states.test(failed(CHECK, read("m_member", "2")));
            final int status = status(connection);

            assertAll(
                    () -> assertThat(changed).isTrue(),
                    () -> assertThat(again).isFalse(),
                    () -> assertThat(status).isEqualTo(300));
        }
    }

    // Two rows of the table each checked, as two accounts each checked for its type: the same failure again changes the
    // row not yet changed
    @Test
    void setsEachRowTheTryFoundInTurnWhileTheCheckStillFails() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates states = states(connection);
            final boolean first = states.test(failed(CHECK, read("m_member", "2"), read("m_member", "3")));
            final boolean second = states.test(failed(CHECK, read("m_member", "2"), read("m_member", "3")));

            assertAll(
                    () -> assertThat(first).isTrue(),
                    () -> assertThat(second).isTrue(),
                    () -> assertThat(status(connection, 2)).isEqualTo(300),
                    () -> assertThat(status(connection, 3)).isEqualTo(300));
        }
    }

    @Test
    void setsTheLastRowOfTheEntitysTableTheTryFoundWhateverTheCaseOfItsName() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            states(connection, (ignoredGuard, ignoredField) -> Optional.of("600")).test(failed(CHECK,
                    read("M_MEMBER", "1"), read("m_other", "2"), read("m_member", "2")));

            assertThat(status(connection)).isEqualTo(600);
        }
    }

    @Test
    void setsTheRowForTheCheckThatRecordsTheCodeTheFailureHoldsWhenTheExceptionIsThrownElsewhere()
            throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final TryOutcome recorded = failed("MemberRecords.throwIfFailed:25", read("m_member", "2")).toBuilder()
                    .text("{\"errors\": [{\"defaultUserMessage\": \"Failed due to: not.an.active.member.\"}]}")
                    .build();
            states(connection).test(recorded);

            assertThat(status(connection)).isEqualTo(300);
        }
    }

    @Test
    void setsTheRowsColumnToTheConstantACheckComparesItWithWithoutAskingForAValue()
            throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            states(connection, (ignoredGuard, ignoredField) -> Optional.empty())
                    .test(failed("BucketValidator.validateWorking:11", read("m_bucket", "2")));

            assertThat(Members.bucketType(connection)).isEqualTo("WORKING");
        }
    }

    @Test
    void setsTheRowAJpaProviderReadWithItsNamesQuotedAndItsConditionInBrackets()
            throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            states(connection, (ignoredGuard, ignoredField) -> Optional.empty())
                    .test(failed("BucketValidator.validateFound:29", Members.jpaRead("m_bucket", "2")));

            assertThat(Members.bucketType(connection)).isEqualTo("WORKING");
        }
    }
}
