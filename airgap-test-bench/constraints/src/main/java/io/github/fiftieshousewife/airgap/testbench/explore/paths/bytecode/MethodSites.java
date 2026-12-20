package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;

/**
 * A method's error sites: each throw of an exception that no handler in the same method catches. A throw a handler
 * here catches only moves to the handler, whose own throw, if it has one, is the site.
 */
public final class MethodSites {

    private final MethodConditions conditions;
    private final MethodNode method;
    private final MethodExpressions expressions;
    private final Handlers handlers;

    private MethodSites(final MethodConditions conditions, final UnaryOperator<String> superclassOf) {
        this.conditions = conditions;
        this.method = conditions.getMethod();
        this.expressions = conditions.getExpressions();
        this.handlers = new Handlers(method, superclassOf);
    }

    /**
     * @param conditions the method's conditions, which hold its class, its code and its values
     * @param superclassOf each class's superclass, by internal name, or null where it isn't known
     * @return the method's sites
     */
    public static List<Site> of(final MethodConditions conditions, final UnaryOperator<String> superclassOf) {
        return new MethodSites(conditions, superclassOf).sites(Opcodes.ATHROW);
    }

    /**
     * @param conditions the conditions of a method that makes an exception for its caller to throw, as a lambda
     *     given to {@code orElseThrow} does
     * @return each return of an exception the method made
     */
    public static List<Site> returned(final MethodConditions conditions) {
        return new MethodSites(conditions, ignored -> null).sites(Opcodes.ARETURN);
    }

    private List<Site> sites(final int opcode) {
        final List<Site> sites = new ArrayList<>();
        for (int at = 0; at < method.instructions.size(); at++) {
            if (method.instructions.get(at).getOpcode() != opcode) {
                continue;
            }
            final Expression thrown = expressions.onStack(at, 0);
            if (isSite(thrown, at, opcode)) {
                sites.add(Site.builder()
                        .where(Places.of(conditions, at))
                        .at(at)
                        .failure(thrown)
                        .arguments(madeWith(thrown))
                        .build());
            }
        }
        return sites;
    }

    private boolean isSite(final Expression thrown, final int at, final int opcode) {
        if (opcode == Opcodes.ARETURN) {
            return thrown instanceof Made;
        }
        return !(thrown instanceof Made) || !handlers.catches(at, ((Made) thrown).getType());
    }

    // The arguments of the constructor called on an object this method made
    private List<Expression> madeWith(final Expression thrown) {
        return Constructions.of(conditions, thrown)
                .map(at -> expressions.arguments(at, Constructions.argumentCount(method.instructions.get(at))))
                .orElse(Collections.emptyList());
    }

}
