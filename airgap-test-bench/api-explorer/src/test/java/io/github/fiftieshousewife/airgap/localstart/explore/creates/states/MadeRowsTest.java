package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.Test;

// The create that made a table is found whatever the case of its name; a body sends the latest fresh row's value in
// place of each row it stands in for, through a chain of them, only in the field that sent the old row; the create
// is sent again only once it made a row
class MadeRowsTest {

    @Test
    void sendsTheLatestFreshRowsValueInPlaceOfEachRowItStandsFor() {
        final MadeRows made = new MadeRows();
        made.made("M_SAVINGS_ACCOUNT", "POST /api/savingsaccounts", () -> 200);
        made.point("accountId", "EXT-001", "ag1");
        made.point("accountId", "ag1", "ag2");

        assertAll(
                () -> assertThat(made.createOf("m_savings_account")).isEqualTo("POST /api/savingsaccounts"),
                () -> assertThat(made.pointed(Map.of("accountId", "EXT-001", "officeId", "EXT-001")))
                        .containsEntry("accountId", "ag2").containsEntry("officeId", "EXT-001"),
                () -> assertThat(made.another("POST /api/savingsaccounts")).isEqualTo(200),
                () -> assertThat(made.another("POST /api/clients")).isZero());
    }
}
