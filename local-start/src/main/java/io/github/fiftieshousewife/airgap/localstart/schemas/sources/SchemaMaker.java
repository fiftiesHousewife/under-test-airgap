package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;

/** One way an application makes its schema: the tool, such as Liquibase, and what was found, with the file. */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class SchemaMaker {
    @Getter(AccessLevel.PACKAGE) String tool;
    @Getter(AccessLevel.PACKAGE) String found;
}
