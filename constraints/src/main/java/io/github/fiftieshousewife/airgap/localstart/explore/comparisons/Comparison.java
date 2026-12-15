package io.github.fiftieshousewife.airgap.localstart.explore.comparisons;

import java.util.List;
import lombok.Value;

/**
 * One comparison the application's code made while it served a request, as the agent kept it: what compared (a
 * method called, such as {@code equals} or {@code valueOf}, or {@code ints}, {@code branch} or {@code index} for an
 * instruction), the getter or field the value was last read by, if any, the values compared, and the items or
 * constants a value was looked for among.
 */
@Value
public class Comparison {

    String kind;
    String read;
    List<String> values;
    List<String> among;
}
