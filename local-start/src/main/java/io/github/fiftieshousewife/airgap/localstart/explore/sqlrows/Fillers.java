package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.time.LocalDate;
import java.util.Optional;
import lombok.Value;

/** What a row made with SQL fills a column that may not be NULL with: the run's date, and values the columns need. */
@Value
public class Fillers {

    LocalDate today;
    ColumnValues columns;

    /**
     * @param today the run's date
     * @return fillers of each column's type only
     */
    public static Fillers of(final LocalDate today) {
        return new Fillers(today, (ignoredTable, ignoredColumn) -> Optional.empty());
    }
}
