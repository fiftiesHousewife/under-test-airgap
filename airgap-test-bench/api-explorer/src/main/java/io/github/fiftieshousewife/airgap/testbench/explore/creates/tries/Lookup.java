package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.JoinedRow;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

/**
 * A value a try sent, as the SQL the try caused looked it up: the table and column, and whether a row held it. A
 * lookup by a column a foreign key refers to, such as a table's id, is a reference to a row of that table; any other
 * is a check that the value is unique. A lookup of the logged-in user's name, which the login sent rather than the
 * try, asks for a row holding that name; so does a lookup of a join table's row relating two ids the body sends,
 * which changes neither field. Its conditions are what the row it looked for had to meet, if its SQL could
 * be read.
 */
@Value
@Builder(toBuilder = true)
public class Lookup {

    private static final Pattern NUMBER = Pattern.compile("\\d{1,18}");

    String table;
    String column;
    String value;
    boolean found;
    boolean referred;
    boolean unique;
    boolean user;
    boolean relating;
    RowConditions conditions;

    /**
     * @return the row the lookup asks for holding the value it looked for: its conditions, with the column it looked
     *     up by holding the value, as the application reads its user's row by the name the login gave, or a reset
     *     by the key it was sent
     */
    public Lookup holdingItsValue() {
        final Map<String, String> own = new LinkedHashMap<>();
        List<JoinedRow> joined = Collections.emptyList();
        if (conditions != null) {
            own.putAll(conditions.getOwn());
            joined = conditions.getJoined();
        }
        own.put(column, value);
        return toBuilder().conditions(RowConditions.builder().table(table).lookedUpBy(column).own(own).joined(joined)
                .build()).build();
    }

    /**
     * @return whether the lookup is a reference with conditions beside its key, as a product read by its id and its
     *     type, which a row holding the key alone may fail
     */
    public boolean isStricterThanItsKey() {
        return referred && conditions != null && !conditions.getOwn().isEmpty();
    }

    /**
     * @param field the field the row is found for
     * @param body the values the try's body sends, by field
     * @return the lookup, its row holding none of the numbers the body's other fields send, as an id another field
     *     sends would leave a later lookup by it tied to two fields (see RowConditions); a code two fields send, as a
     *     currency's, may be one row's
     */
    public Lookup avoiding(final String field, final Map<String, String> body) {
        final Set<String> others = body.entrySet().stream().filter(each -> !each.getKey().equals(field))
                .map(Map.Entry::getValue).filter(Objects::nonNull).filter(value -> NUMBER.matcher(value).matches())
                .collect(Collectors.toSet());
        return conditions == null ? this : toBuilder().conditions(conditions.toBuilder().avoided(others).build())
                .build();
    }

    /**
     * @param id the id of a row made with SQL for it
     * @return what tells that row from the others made in its table: its id, or the two ids a relating lookup's row
     *     holds, as one join table's rows may share either
     */
    public String madeAs(final String id) {
        return relating ? new TreeMap<>(holdingItsValue().getConditions().getOwn()).toString() : id;
    }

    /** @return whether it may only check the value is free: by a column a unique key holds, which no key refers to */
    public boolean isFreeCheck() {
        return unique && !referred;
    }
}
