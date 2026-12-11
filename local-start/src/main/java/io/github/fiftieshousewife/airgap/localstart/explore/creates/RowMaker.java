package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Optional;

/** Makes a row with SQL that meets a lookup's conditions (see the explorer's sqlrows package). */
public interface RowMaker {

    /**
     * @param lookup the lookup that found no row
     * @return why the row couldn't be made, if it couldn't
     */
    Optional<String> make(Lookup lookup);
}
