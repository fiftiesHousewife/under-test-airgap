package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Constructions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Places;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The sites of errors a method collects before it throws: where a site's way checks whether a list the method made is
// empty, each addition to that list is a site of its own, its code the text the added error was made with
final class Accumulated {

    private static final Set<String> CHECKS = new HashSet<>(Arrays.asList("isEmpty", "size"));
    private final MethodConditions conditions;

    Accumulated(final MethodConditions conditions) {
        this.conditions = conditions;
    }

    List<PathTo> of(final List<PathTo> paths) {
        final Set<Expression> lists = new HashSet<>();
        paths.forEach(path -> path.getConditions().forEach(condition -> addChecked(condition, lists)));
        final List<PathTo> added = new ArrayList<>();
        if (lists.isEmpty()) {
            return added;
        }
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final AbstractInsnNode each = conditions.getMethod().instructions.get(at);
            if (each instanceof MethodInsnNode && ((MethodInsnNode) each).name.startsWith("add")) {
                added.addAll(addedAt((MethodInsnNode) each, at, lists));
            }
        }
        return added;
    }

    private static void addChecked(final Condition condition, final Set<Expression> lists) {
        if (condition.getLeft() instanceof CallOf) {
            final CallOf call = (CallOf) condition.getLeft();
            if (CHECKS.contains(call.getName()) && call.getReceiver() instanceof Made) {
                lists.add(call.getReceiver());
            }
        }
    }

    private List<PathTo> addedAt(final MethodInsnNode add, final int at, final Set<Expression> lists) {
        final List<Expression> arguments = Actuals.at(conditions, add, at).getArguments();
        final Expression list = Actuals.at(conditions, add, at).getReceiver();
        if (!lists.contains(list) || arguments.isEmpty()) {
            return Collections.emptyList();
        }
        final Site site = Site.builder()
                .where(Places.of(conditions, at))
                .at(at)
                .failure(new Constant("added to the error list"))
                .arguments(madeWith(arguments.get(arguments.size() - 1)))
                .build();
        final List<PathTo> ways = new ArrayList<>();
        conditions.of(at).forEach(way -> ways.add(new PathTo(way, site)));
        return ways;
    }

    private List<Expression> madeWith(final Expression error) {
        return Constructions.of(conditions, error)
                .map(at -> Actuals.at(conditions, (MethodInsnNode) conditions.getMethod().instructions.get(at), at)
                        .getArguments())
                .orElse(Collections.singletonList(error));
    }
}
