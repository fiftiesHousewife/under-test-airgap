package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.Collections;
import java.util.Set;

/** One create, run against the application: its tries sent until they end. */
public interface CreateRun {

    /** @return the create, such as {@code POST /loans} */
    String name();

    /** @return the table its tries' INSERTs reached, a failed one included; empty if none did */
    String reached();

    /**
     * @return the tables the code of the methods its tries entered saves a row in, whether or not a try reached the
     *     save; empty if none was read
     */
    default Set<String> saves() {
        return Collections.emptySet();
    }

    /**
     * @param rows what gives a row for a lookup no row met, after which the tries go on
     * @return how the tries ended
     */
    Next run(RowMaker rows);
}
