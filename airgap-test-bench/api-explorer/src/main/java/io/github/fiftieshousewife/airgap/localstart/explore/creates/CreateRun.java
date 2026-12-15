package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;

/** One create, run against the application: its tries sent until they end. */
public interface CreateRun {

    /** @return the create, such as {@code POST /loans} */
    String name();

    /** @return the table its tries' INSERTs reached, a failed one included; empty if none did */
    String reached();

    /**
     * @param rows what gives a row for a lookup no row met, after which the tries go on
     * @return how the tries ended
     */
    Next run(RowMaker rows);
}
