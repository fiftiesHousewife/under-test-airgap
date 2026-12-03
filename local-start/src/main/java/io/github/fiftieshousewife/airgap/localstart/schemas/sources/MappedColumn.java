package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import lombok.Builder;
import lombok.Value;

/** A column an ORM mapping names: its name, the Java type it is read as, if given, and whether it is the key. */
@Value
@Builder
public class MappedColumn {
    String name;
    String javaType;
    boolean key;
    boolean identity;
}
