package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * What a lookup no row met is given: the id of a row made with SQL for the field that asked, which that field alone
 * is then sent; the asking create's end, as the row can't be had; or neither, as a create made rows of the table, which
 * the lookup is sent again to find.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class GivenRow {

    String id;
    Next end;

    /** @return a row neither made for the lookup nor refused it, as a create made rows of its table */
    public static GivenRow lookAgain() {
        return new GivenRow(null, null);
    }

    /** @param id the id of the row made for the lookup @return that row */
    public static GivenRow made(final String id) {
        return new GivenRow(id, null);
    }

    /** @param end how the asking create ends @return no row, and that end */
    public static GivenRow ended(final Next end) {
        return new GivenRow(null, end);
    }
}
