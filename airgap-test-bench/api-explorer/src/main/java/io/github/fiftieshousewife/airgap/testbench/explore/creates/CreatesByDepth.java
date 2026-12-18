package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.parents.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The creates of an API document, run in turn by how many ids their paths hold: those at the top level first, such as
 * {@code POST /loans}, then those under one id, {@code POST /loans/{loanId}/charges}, each once its parents have made
 * the rows its path names (see ParentRows), then those under two. A POST whose path ends in an id acts on a row; it
 * makes none, so it isn't a create.
 */
public final class CreatesByDepth {

    private CreatesByDepth() {
    }

    /** Runs a set of creates. */
    public interface Runner {

        /**
         * @param creates the creates, run in the order of their tables
         * @return how each ended, by its route
         * @throws IOException if the run can't read what it needs
         */
        Map<String, Next> run(List<Operation> creates) throws IOException;
    }

    /**
     * @param operations every operation of the document
     * @param parents the rows the creates made, which this keeps each set's in
     * @param runner what runs each set
     * @return how each create ended, one not run blocked by the create of its parent that made no row
     * @throws IOException if a set can't be run
     */
    public static Map<String, Next> run(final Collection<Operation> operations, final ParentRows parents,
            final Runner runner) throws IOException {
        final Map<Long, List<Operation>> byDepth = new TreeMap<>(operations.stream()
                .filter(CreatesByDepth::isCreate).collect(Collectors.groupingBy(CreatesByDepth::depthOf)));
        final Map<String, Next> ended = new LinkedHashMap<>();
        for (final List<Operation> creates : byDepth.values()) {
            final Map<Boolean, List<Operation>> ready = creates.stream()
                    .collect(Collectors.partitioningBy(create -> parents.isReady(create.key())));
            final Map<String, Next> blocked = new LinkedHashMap<>();
            ready.get(false).forEach(create -> blocked.put(create.key(), Next.blocked(parents.unmade(create.key()))));
            ended.putAll(parents.keep(blocked));
            final List<Operation> runnable = ready.get(true);
            if (!runnable.isEmpty()) {
                ended.putAll(parents.keep(runner.run(runnable)));
            }
        }
        return ended;
    }

    /**
     * @param operation an operation of the document
     * @return whether it is a POST whose path doesn't end in an id
     */
    public static boolean isCreate(final Operation operation) {
        return operation.key().startsWith("POST ") && !operation.key().endsWith("}");
    }

    private static long depthOf(final Operation operation) {
        return operation.key().chars().filter(each -> each == '{').count();
    }
}
