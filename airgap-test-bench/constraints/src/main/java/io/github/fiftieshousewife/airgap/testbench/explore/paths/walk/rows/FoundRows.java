package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import lombok.Value;

/**
 * The rows a query a request ran found, and the code that ran it, as {@code class.method(File.java:line)}: whole
 * where the application read to the end, so 0 rows is a lookup that found nothing.
 */
@Value
public class FoundRows {
    String caller;
    int rows;
    boolean whole;
}
