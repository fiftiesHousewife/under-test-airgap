package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NewestRowsTest {

    private static final Table OFFENDERS = new Table("OFFENDERS", Arrays.asList(
            Column.builder().name("OFFENDER_ID").type("BIGINT").identity(true).build(),
            Column.builder().name("OFFENDER_NO").type("VARCHAR").build()), Collections.emptyList());

    @Test
    void takesAPathFieldsValueFromTheColumnItNamesElseTheIdentityForAnId() {
        assertAll(
                () -> assertThat(NewestRows.columnFor(OFFENDERS, "offenderNo")).contains("OFFENDER_NO"),
                () -> assertThat(NewestRows.columnFor(OFFENDERS, "offenderId")).contains("OFFENDER_ID"),
                () -> assertThat(NewestRows.columnFor(OFFENDERS, "bookingId")).contains("OFFENDER_ID"),
                () -> assertThat(NewestRows.columnFor(OFFENDERS, "prisonCode")).isEqualTo(Optional.empty()));
    }
}
