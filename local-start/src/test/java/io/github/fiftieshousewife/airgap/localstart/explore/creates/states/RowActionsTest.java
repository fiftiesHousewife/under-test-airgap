package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

// On the small lending API's document: the actions on a savings account, a POST under the account's id whose query's
// action the document lists no values of, are learned once, by sending the action with a value no code takes to the
// first account they are wanted for, and are each value learned, in order, sent the account's key by its path's name;
// a create with no POST under its rows' ids has none
class RowActionsTest {

    @Test
    void learnsTheValuesOfThePostUnderARowsIdOnceAsTheActionsOnTheRowsItsCreateMakes() throws IOException {
        final List<String> probes = new ArrayList<>();
        final RowActions actions = RowActions.of(ApiDocument.operations(TestApplications.resource(
                SmallLending.class, "small-lending.json"), Urls.of("http://localhost:1/")), (unknown, key) -> {
                    probes.add(String.format(Locale.ROOT, "%s %s %s", unknown.getField(), unknown.getValue(), key));
                    return List.of("approve", "activate");
                });

        final List<RowAction> first = actions.on("POST /api/savingsaccounts", "7");
        final List<RowAction> again = actions.on("POST /api/savingsaccounts", "8");

        assertAll(
                () -> assertThat(first).extracting(RowAction::getValue).containsExactly("approve", "activate"),
                () -> assertThat(again).isEqualTo(first),
                () -> assertThat(probes).containsExactly("command " + RowActions.UNKNOWN + " 7"),
                () -> assertThat(first.get(0).values("7")).containsEntry("accountId", "7")
                        .containsEntry("command", "approve"),
                () -> assertThat(actions.has("POST /api/clients")).isFalse());
    }

    // An action by a path of its own after the row's key, or by a verb after a colon; a POST under the key whose path
    // has a GET too is a collection of rows of its own, not an action
    @Test
    void findsTheActionsNamedByAPathOfTheirOwnAndByAColon() {
        final RowActions actions = RowActions.of(List.of(operation("POST", ""), operation("POST", "/{}/activate"),
                operation("POST", "/{}:close"), operation("POST", "/{}/charges"), operation("GET", "/{}/charges")));
        final List<RowAction> found = actions.on("POST /accounts", "7");
        assertAll(
                () -> assertThat(found).extracting(RowAction::name).containsExactly(
                        "POST /accounts/{accountId}/activate", "POST /accounts/{accountId}:close"),
                () -> assertThat(found.get(0).values("7")).isEqualTo(Map.of("accountId", "7")));
    }

    private static Operation operation(final String method, final String path) {
        try {
            return Operation.builder().method(method).url(URI.create("http://localhost/accounts"
                    + path.replace("{}", "%7BaccountId%7D")).toURL()).build();
        } catch (MalformedURLException unread) {
            throw new IllegalArgumentException(unread);
        }
    }
}
