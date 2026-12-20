package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Value;

/**
 * A call a method makes on an object its caller passes in, such as a lambda's functional method, and the conditions on
 * the way to it: the caller that passes a lambda runs the lambda's body there.
 */
@Value
public class Run {

    List<Condition> conditions;
    CallOf call;

    /**
     * @param conditions the conditions that hold on the way to the call, nearest first
     * @param call the call, on a parameter
     */
    public Run(final List<Condition> conditions, final CallOf call) {
        this.conditions = Collections.unmodifiableList(new ArrayList<>(conditions));
        this.call = call;
    }

    /**
     * @param actual the value each parameter of the method has where a caller calls it
     * @param before the caller's conditions on the way to the call, nearest first
     * @return this call in the caller's terms, continued back through the caller's conditions
     */
    public Run from(final Substitution actual, final List<Condition> before) {
        final List<Condition> all = new ArrayList<>(Condition.with(conditions, actual));
        all.addAll(before);
        final Expression receiver = call.getReceiver().with(actual);
        final List<Expression> arguments = new ArrayList<>();
        call.getArguments().forEach(each -> arguments.add(each.with(actual)));
        return new Run(all, call.toBuilder().receiver(receiver).arguments(arguments).build());
    }
}
