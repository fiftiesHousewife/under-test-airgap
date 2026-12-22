package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.List;
import lombok.Value;

/** A path no run over the graph reaches the site of, and the path's conditions no gate the runs met holds. */
@Value
public class Disagreement {
    PathTo path;
    List<Condition> unmatched;

    @Override
    public String toString() {
        return path.getSite() + " IF " + path.getConditions() + ", no gate held " + unmatched;
    }
}
