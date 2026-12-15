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

// Tries a row's state can't be changed for: no exception, a 2xx, no check read, no value passing, no row found or
// there, or a value the column can't hold
class GuardStatesDeclinedTest {

    @Test
    void changesNothingForATryWithNoExceptionOrA2xx() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates states = states(connection, (ignoredGuard, ignoredField) -> Optional.of("600"));

            assertAll(
                    () -> assertThat(states.test(TryOutcome.builder().status(403).read(read("m_member", "2"))
                            .build())).isFalse(),
                    () -> assertThat(states.test(failed(CHECK, read("m_member", "2"))
                            .toBuilder().status(200).build())).isFalse(),
                    () -> assertThat(status(connection)).isEqualTo(100));
        }
    }

    @Test
    void changesNothingWhenNoCheckIsReadNoValuePassesOrTheTryFoundNoRowOfTheTable()
            throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates none = states(connection, (ignoredGuard, ignoredField) -> Optional.empty());
            final GuardStates any = states(connection, (ignoredGuard, ignoredField) -> Optional.of("600"));

            assertAll(
                    () -> assertThat(any.test(failed("MemberValidator.validateNamed:36", read("m_member", "2"))))
                            .isFalse(),
                    () -> assertThat(none.test(failed(CHECK, read("m_member", "2"))))
                            .isFalse(),
                    () -> assertThat(any.test(failed(CHECK, read("m_other", "2"))))
                            .isFalse(),
                    () -> assertThat(status(connection)).isEqualTo(100));
        }
    }

    @Test
    void changesNothingWhenTheRowIsNotThereOrTheDatabaseRefusesTheValue() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates text = states(connection, (ignoredGuard, ignoredField) -> Optional.of("ACTIVE"));
            final GuardStates any = states(connection, (ignoredGuard, ignoredField) -> Optional.of("600"));

            assertAll(
                    () -> assertThat(any.test(failed(CHECK, read("m_member", "9"))))
                            .isFalse(),
                    () -> assertThat(text.test(failed(CHECK, read("m_member", "2"))))
                            .isFalse(),
                    () -> assertThat(status(connection)).isEqualTo(100));
        }
    }
}
