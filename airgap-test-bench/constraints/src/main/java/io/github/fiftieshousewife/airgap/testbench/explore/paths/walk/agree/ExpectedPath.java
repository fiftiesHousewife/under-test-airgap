package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

/**
 * A path path reading found, as the agreement check needs it: the site, the method and line it is at, and the path's
 * conditions as text in the handler's terms.
 */
@Value
@Builder
public class ExpectedPath {
    String site;
    String method;
    int line;
    List<String> conditions;

    /** @return the path as the check needs it */
    public static ExpectedPath of(final PathTo p) {
        final Site s = p.getSite();
        return ExpectedPath.builder()
                .site(s.toString())
                .method(s.getPlace().substring(0, s.getPlace().lastIndexOf('@')))
                .line(Integer.parseInt(s.getWhere().substring(s.getWhere().lastIndexOf(':') + 1)))
                .conditions(p.getConditions().stream().map(String::valueOf).collect(Collectors.toList()))
                .build();
    }

    /** @return the paths whose sites are of kinds the graph holds, as the check needs them */
    public static List<ExpectedPath> inGraph(final List<PathTo> paths) {
        return paths.stream()
                .filter(p -> GraphAgreement.isInGraph(p.getSite()))
                .map(ExpectedPath::of)
                .collect(Collectors.toList());
    }
}
