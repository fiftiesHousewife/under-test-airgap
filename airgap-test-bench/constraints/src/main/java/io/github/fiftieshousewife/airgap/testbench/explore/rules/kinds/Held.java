package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import java.util.List;

/** A rule as a kind sees it: the field it is on, the values it holds, and how firm its source is. */
public interface Held {

    /** @return the field's whole path, such as {@code order.allocationRule} */
    FieldPath getFieldPath();

    /** @return the closed set, the bound, the pattern or the other field the rule holds */
    List<String> getValues();

    /** @return the firmness of the rule's source, 0 for the firmest */
    int firmness();
}
