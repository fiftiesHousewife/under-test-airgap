package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import lombok.Value;

/** One way an application makes its schema: the tool, such as Liquibase, and what was found, with the file. */
@Value
public class SchemaMaker {
    String tool;
    String found;
}
