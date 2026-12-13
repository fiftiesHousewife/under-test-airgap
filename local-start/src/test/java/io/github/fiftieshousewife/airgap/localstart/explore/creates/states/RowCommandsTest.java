package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

// On the small lending API's document: the commands on a savings account, a POST under the account's id whose query's
// command the document lists no values of, are learned once, by sending the command with a value no code takes to the
// first account they are wanted for, and are each value learned, in order, sent the account's key by its path's name;
// a create with no POST under its rows' ids has none
class RowCommandsTest {

    @Test
    void learnsTheValuesOfThePostUnderARowsIdOnceAsTheCommandsOnTheRowsItsCreateMakes() throws IOException {
        final List<String> probes = new ArrayList<>();
        final RowCommands commands = RowCommands.of(ApiDocument.operations(TestApplications.resource(
                SmallLending.class, "small-lending.json"), Urls.of("http://localhost:1/")), (unknown, key) -> {
                    probes.add(String.format(Locale.ROOT, "%s %s %s", unknown.getField(), unknown.getValue(), key));
                    return List.of("approve", "activate");
                });

        final List<RowCommand> first = commands.on("POST /api/savingsaccounts", "7");
        final List<RowCommand> again = commands.on("POST /api/savingsaccounts", "8");

        assertAll(
                () -> assertThat(first).extracting(RowCommand::getValue).containsExactly("approve", "activate"),
                () -> assertThat(again).isEqualTo(first),
                () -> assertThat(probes).containsExactly("command " + RowCommands.UNKNOWN + " 7"),
                () -> assertThat(first.get(0).values("7")).containsEntry("accountId", "7")
                        .containsEntry("command", "approve"),
                () -> assertThat(commands.has("POST /api/clients")).isFalse());
    }
}
