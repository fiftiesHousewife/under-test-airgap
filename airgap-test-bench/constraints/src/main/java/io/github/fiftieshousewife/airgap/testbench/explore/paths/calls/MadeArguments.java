package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Summary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Constructions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.Map;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// An object a method makes and passes on, given the fields its constructor stores, in the method's terms
final class MadeArguments {

    private final Summaries summaries;
    private final MethodConditions conditions;
    private final int depth;

    MadeArguments(final Summaries summaries, final MethodConditions conditions, final int depth) {
        this.summaries = summaries;
        this.conditions = conditions;
        this.depth = depth;
    }

    Expression filled(final Expression argument) throws AnalyzerException {
        if (!(argument instanceof Made) || !((Made) argument).getFields().isEmpty()) {
            return argument;
        }
        final Integer at = Constructions.of(conditions, argument).orElse(null);
        if (at == null) {
            return argument;
        }
        final MethodInsnNode constructor = (MethodInsnNode) conditions.getMethod().instructions.get(at);
        final Summary summary = summaries.of(new Called(constructor.owner, constructor.name, constructor.desc),
                depth + 1);
        final Map<String, Expression> stored = summary.getStored();
        final Made made = (Made) argument;
        final Made filled = new Made(made.getType(), made.getAt(), stored);
        return filled.with(Actuals.of(Actuals.at(conditions, constructor, at), summaries.knownValues(depth)));
    }
}
