package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import java.util.List;
import lombok.Value;

/** A table of the stand-in's schema, with its columns and its foreign keys. */
@Value
public class Table {

    String name;
    List<Column> columns;
    List<ForeignKey> keys;
}
