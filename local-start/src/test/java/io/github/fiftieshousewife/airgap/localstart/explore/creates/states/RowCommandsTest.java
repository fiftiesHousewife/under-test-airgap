package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import org.junit.jupiter.api.Test;

// On the small lending API's document: the commands on a savings account are each value of the field its POST under
// the account's id allows, in the document's order, sent the account's key by its path's name; a create with no POST
// under its rows' ids has none
class RowCommandsTest {

    @Test
    void readsEachValueOfThePostUnderARowsIdAsACommandOnTheRowsItsCreateMakes() throws IOException {
        final RowCommands commands = RowCommands.of(ApiDocument.operations(TestApplications.resource(
                SmallLending.class, "small-lending.json"), Urls.of("http://localhost:1/")));

        assertAll(
                () -> assertThat(commands.on("POST /api/savingsaccounts")).extracting(RowCommand::getValue)
                        .containsExactly("approve", "undoapproval", "reject", "activate"),
                () -> assertThat(commands.on("POST /api/savingsaccounts").get(0).values("7"))
                        .containsEntry("accountId", "7").containsEntry("command", "approve"),
                () -> assertThat(commands.on("POST /api/clients")).isEmpty());
    }
}
