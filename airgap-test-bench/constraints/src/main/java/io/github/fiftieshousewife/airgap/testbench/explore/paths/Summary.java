package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.Builder;
import lombok.Value;

/**
 * What the analysis keeps of a method for its callers: each way to an error site in it or in a method it calls, in
 * terms of its own parameters, and the value it returns.
 */
@Value
@Builder
public class Summary {

    @Builder.Default List<PathTo> paths = Collections.emptyList();
    @Builder.Default Expression returned = new Unknown("no return");
    @Builder.Default Map<String, Expression> stored = Collections.emptyMap();
    @Builder.Default List<PathTo> supplied = Collections.emptyList();
    @Builder.Default List<Run> runs = Collections.emptyList();

    /**
     * @return the ways to each exception the method makes and returns for its caller to throw, as a lambda given to
     *     {@code orElseThrow} does
     */
    public List<PathTo> getSupplied() {
        return Collections.unmodifiableList(new ArrayList<>(supplied));
    }

    /** @return each call the method makes on an object its caller passes in, which may be a lambda's body */
    public List<Run> getRuns() {
        return Collections.unmodifiableList(new ArrayList<>(runs));
    }

    /** @return for a constructor, what it stores in each field of the object, in terms of its parameters */
    public Map<String, Expression> getStored() {
        return Collections.unmodifiableMap(new TreeMap<>(stored));
    }

    /** @return the ways to error sites, which the builder may have been given as any list */
    public List<PathTo> getPaths() {
        return Collections.unmodifiableList(new ArrayList<>(paths));
    }
}
