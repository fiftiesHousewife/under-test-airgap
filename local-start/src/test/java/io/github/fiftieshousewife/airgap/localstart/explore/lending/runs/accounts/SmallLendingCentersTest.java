package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose list of ids the document types as whole numbers, read by a JSON reader that fails on an item that
// isn't one: each item is sent a number, so a missing group is looked up, and the center is made. The code at the
// missing group's frame names the list, which the body sends by its items, so the list isn't added again empty
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingCentersTest {

    @Test
    void sendsTheListsItemsNumbersAndMakesTheCenter(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/centers");
        assertAll(
                () -> assertThat(lending.served()).filteredOn(served -> served.contains(" /api/centers "))
                        .noneMatch(served -> served.contains("\"groupMembers\":[]")),
                () -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                        .isEqualTo(Next.Step.MADE));
    }
}
