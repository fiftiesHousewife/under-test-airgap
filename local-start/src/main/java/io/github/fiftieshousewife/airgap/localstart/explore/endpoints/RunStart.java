package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import java.util.Map;
import lombok.Value;

/**
 * Where a POST endpoint's run starts: the salt its markers are made from, the same in every run, and the create that
 * wrote each table's rows in the stage's starting rows, by table, so an action on such a row is found through the
 * create that wrote it.
 */
@Value
public class RunStart {
    String salt;
    Map<String, String> writers;
}
