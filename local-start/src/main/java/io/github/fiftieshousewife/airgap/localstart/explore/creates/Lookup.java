package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.function.Function;
import lombok.Builder;
import lombok.Value;

/**
 * A value a try sent, as the SQL the try caused looked it up: the table and column, and whether a row held it. A
 * lookup by a column a foreign key refers to, such as a table's id, is a reference to a row of that table; any other
 * is a check that the value is unique. Its conditions are what the row it looked for had to meet, if its SQL could
 * be read.
 */
@Value
@Builder
public class Lookup {

    String table;
    String column;
    String value;
    boolean found;
    boolean referred;
    RowConditions conditions;

    /**
     * @param sent the values the try sent
     * @param rows the id of a row that meets a lookup's conditions, if there is one
     * @return whether it is a reference to a row that no row met, by a value the try sent, and that no row holds the
     *     key of, so that it didn't miss only by its other conditions
     */
    public boolean isMissedAmong(final Collection<String> sent, final Function<Lookup, Optional<String>> rows) {
        return !found && referred && sent.contains(value) && !rows.apply(byKeyOnly()).isPresent();
    }

    /** @return this lookup with only its column compared with its value, so a row holding the key meets it */
    public Lookup byKeyOnly() {
        return Lookup.builder().table(table).column(column).value(value).referred(referred)
                .conditions(RowConditions.builder().table(table).lookedUpBy(column)
                        .own(Collections.singletonMap(column, value)).build()).build();
    }
}
