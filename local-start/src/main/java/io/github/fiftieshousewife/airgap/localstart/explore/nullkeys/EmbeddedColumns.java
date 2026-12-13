package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.List;
import lombok.Value;

/** The columns of an object an entity embeds, in its table: all NULL in a row, the entity's object is null. */
@Value
public class EmbeddedColumns {

    String table;
    List<String> columns;
}
