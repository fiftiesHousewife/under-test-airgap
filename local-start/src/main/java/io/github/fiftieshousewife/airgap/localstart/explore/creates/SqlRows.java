package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.sql.SQLException;
import java.util.Optional;

// Rows the creates' lookups need, found and made with SQL in the stand-in database
final class SqlRows {

    private SqlRows() {
    }

    // The id of a row that meets the lookup, if one does; a query that fails isn't read as no row
    static Optional<String> found(final ConditionRows rows, final Lookup lookup) {
        try {
            return lookup.getConditions() == null ? Optional.empty()
                    : rows.find(lookup.getConditions(), lookup.getColumn());
        } catch (SQLException unread) {
            throw new RowsUnread(unread);
        }
    }

    // A row made for the lookup's conditions, with a key the database generates, for the field that asked alone
    static GivenRow madeWithSql(final ConditionRows rows, final Lookup lookup) {
        try {
            return GivenRow.made(rows.make(lookup.getConditions() == null
                    ? RowConditions.builder().table(lookup.getTable()).lookedUpBy(lookup.getColumn()).build()
                    : lookup.getConditions(), lookup.getColumn()));
        } catch (SQLException rejected) {
            return GivenRow.ended(Next.stopped(rejected.getMessage()));
        }
    }
}
