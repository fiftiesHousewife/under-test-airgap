package io.github.fiftieshousewife.airgap.localstart.classpath;

import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * A file on the application's class path, or in its project, by its path there, with its text, and whether it came
 * from a library's jar rather than the application's own folders or war.
 */
@Value
@AllArgsConstructor
public class Resource {
    String name;
    String text;
    boolean fromALibrary;

    /** One from the application's own folders or war, with its path there and its text. */
    public Resource(final String name, final String text) {
        this(name, text, false);
    }
}
