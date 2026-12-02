package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

// SQL's words that are never a column's name, and the pseudo-columns some databases answer (rownum, sysdate), which
// no table has. Type names such as date and time are left out: they are columns' names often enough, and a typed
// literal (DATE '2020-01-01') is already a ? in a shape.
final class Keywords {

    private static final Set<String> WORDS = new HashSet<>(Arrays.asList(("select from where and or not null is in"
            + " like ilike between exists as on join inner left right full outer cross natural using group by order"
            + " having limit offset fetch first next rows row only union all distinct insert into values update set"
            + " delete case when then else end asc desc true false default with recursive returning conflict do"
            + " nothing create table if primary key references foreign unique check constraint index drop alter add"
            + " for share nowait skip locked any some escape similar to cast over partition window lateral top merge"
            + " matched intersect except minus nulls last rownum rowid sysdate systimestamp level dual"
            + " current_date current_timestamp current_time current_user localtimestamp").split(" ")));

    private Keywords() {
    }

    static boolean isKeyword(final String word) {
        return WORDS.contains(word);
    }
}
