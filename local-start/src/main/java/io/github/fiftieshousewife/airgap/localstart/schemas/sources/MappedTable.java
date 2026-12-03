package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import java.util.List;
import lombok.Value;

/** A table an ORM mapping names, the file that maps it, and its columns in the order mapped. */
@Value
public class MappedTable {
    String name;
    String source;
    List<MappedColumn> columns;
}
