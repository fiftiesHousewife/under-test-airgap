package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A pass of a run round a loop over a list's items: the loop's test and the call of its method it is passed in, which
 * two calls of the method don't share; the loop; its item in the handler's terms; the pass, counted from 0, or the last
 * pass once the loop is left, -1 for none; and the pass each loop around it was in.
 */
@Value
@Builder(toBuilder = true)
public class Round {
    Object test;
    Object call;
    LoopHead head;
    Each item;
    int pass;
    Map<Each, Integer> outer;
}
