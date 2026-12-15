package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.Optional;

/** Finds the value of an entity's field that passes a check (see {@link Guard}). */
public interface PassingValues {

    /**
     * @param guard the check
     * @param field the entity's field it reads
     * @return the first candidate that passes the check, as text; empty if none does
     */
    Optional<String> valueFor(Guard guard, String field);
}
