package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing;

import io.github.fiftieshousewife.airgap.localstart.words.NameWords;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The fields a try left out that write the NOT NULL columns its INSERT bound a NULL to (see RefusedColumns), each with
// its type, as fields the request lacked: the document's field not sent whose last name has the column's words, if one
// alone has, as office_id is officeId's. The column is firm; the field is a guess by its name, taken only alone
public final class NullColumnFields {

    private NullColumnFields() {
    }

    /**
     * @param columns the NOT NULL columns, as table.column
     * @param types each of the create's fields, by its name, with its type
     * @param sent the names of the fields the try sent
     * @return the fields that write them, with their types
     */
    public static Map<String, String> of(final Collection<String> columns, final Map<String, String> types,
            final Collection<String> sent) {
        final Map<String, String> missing = new LinkedHashMap<>();
        columns.forEach(column -> {
            final String words = NameWords.spoken(column.substring(column.lastIndexOf('.') + 1));
            final List<String> writing = types.keySet().stream().filter(name -> !sent.contains(name)
                    && words.equals(NameWords.spoken(lastName(name)))).collect(Collectors.toList());
            if (writing.size() == 1) {
                missing.put(writing.get(0), types.get(writing.get(0)));
            }
        });
        return missing;
    }

    private static String lastName(final String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
