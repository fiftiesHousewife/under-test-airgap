package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * The test of a loop over a list's items, at the head of the loop: the item each pass takes, in the method's own terms;
 * the condition its side into the loop is taken under; and the instructions of the loop, the test's own among them,
 * and the places after the method's last instruction the graph gives an instruction's second and third nodes.
 */
@Getter
@ToString
@EqualsAndHashCode
public final class LoopHead {

    private final Term item;
    private final Condition continues;
    @Getter(AccessLevel.NONE)
    private final Set<Integer> body;

    public LoopHead(final Term item, final Condition continues, final Set<Integer> body) {
        this.item = item;
        this.continues = continues;
        this.body = Collections.unmodifiableSet(new HashSet<>(body));
    }

    /** @return whether the instruction is in the loop */
    public boolean contains(final int instruction) {
        return body.contains(instruction);
    }
}
