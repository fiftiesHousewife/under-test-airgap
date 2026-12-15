package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.Map;

/** The run of a POST endpoint alone from a stage's starting rows, told which create wrote each table's rows there. */
@FunctionalInterface
public interface StagedRuns {

    /**
     * @param endpoint a POST endpoint
     * @param stage the stage whose starting rows it runs from
     * @param writers the create that wrote each table's rows in those starting rows, by table
     * @return its run
     */
    EndpointRun of(Operation endpoint, int stage, Map<String, String> writers);
}
