package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.util.Collection;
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
     * @return whether it is a reference to a row no row met, by a value the try sent
     */
    public boolean isMissedAmong(final Collection<String> sent) {
        return !found && referred && sent.contains(value);
    }
}
