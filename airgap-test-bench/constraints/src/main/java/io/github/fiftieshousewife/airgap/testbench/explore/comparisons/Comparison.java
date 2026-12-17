package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.List;
import lombok.Value;

/**
 * One comparison the application's code made while it served a request, as the agent kept it: what compared (a
 * method called, such as {@code equals} or {@code valueOf}, or {@code ints}, {@code intOrder}, {@code zero},
 * {@code null}, {@code branch} or {@code index} for an instruction), the getter or field the value was last read by,
 * if any, the values compared, the items or constants a value was looked for among, and where it was and how it came
 * out ({@link Outcome#NONE} where the record holds neither).
 */
@Value
public class Comparison {

    String kind;
    String read;
    List<String> values;
    List<String> among;
    Outcome outcome;
}
