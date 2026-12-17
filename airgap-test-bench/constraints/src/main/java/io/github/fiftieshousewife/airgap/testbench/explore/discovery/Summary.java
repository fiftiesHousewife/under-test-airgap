package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * What one method's bytecode shows about the errors a call to it can end in: each path to an error site, in it or in
 * a method it calls, as the checks met, nearest first, in the method's own terms (its parameters, the fields of the
 * object it is called on, constants, and fields the request's body was read for); whether it returns the object it
 * was called on, as a builder's methods do; and each field of that object it sets from a parameter, by the
 * parameter's place.
 */
@Value
@Builder
public class Summary {

    static final Summary NONE = builder().build();

    @Singular
    List<List<Check>> paths;
    boolean returnsThis;
    @Builder.Default
    Map<String, Integer> stores = Collections.emptyMap();
}
