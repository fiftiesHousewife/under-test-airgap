package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import lombok.Value;

/** A file on the application's class path, or in its project, by its path there, with its text. */
@Value
public class Resource {
    String name;
    String text;
}
