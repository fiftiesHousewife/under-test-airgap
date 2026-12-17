package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// The paths to an instruction of one method, each as the checks it meets, nearest first; a branch that isn't a
// comparison is left out of its path
final class MethodPaths {

    private final Checks checks;
    private final Reach reach;

    MethodPaths(final String owner, final MethodNode method) throws AnalyzerException {
        this.checks = new Checks(owner, method);
        this.reach = new Reach(ControlFlow.of(owner, method));
    }

    List<List<Check>> to(final int at) {
        return reach.paths(at).stream().map(path -> path.stream().map(checks::of).filter(Optional::isPresent)
                .map(Optional::get).collect(Collectors.toList())).collect(Collectors.toList());
    }

    Checks conditions() {
        return checks;
    }
}
