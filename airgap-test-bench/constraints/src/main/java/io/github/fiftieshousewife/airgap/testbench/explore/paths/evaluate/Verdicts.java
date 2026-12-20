package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.UndecidedCause;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What each path does for a body. A path none of whose conditions read the request is clear: what it depends on is
 * the application's own state, which a request doesn't change. A path in a loop over the body's keys fires if it fires
 * for one key.
 */
public final class Verdicts {

    private final Object body;
    private final Context context;

    /** @param body the body, as maps, lists, texts, numbers, booleans and nulls, as a JSON library reads it */
    public Verdicts(final Object body) {
        this(body, ChainRows.NONE);
    }

    /**
     * @param body the body, as maps, lists, texts, numbers, booleans and nulls, as a JSON library reads it
     * @param rows the rows the chain made before this request, which a read by id finds
     */
    public Verdicts(final Object body, final ChainRows rows) {
        this(body, rows, MethodRuns.NONE);
    }

    /**
     * @param body the body, as maps, lists, texts, numbers, booleans and nulls, as a JSON library reads it
     * @param rows the rows the chain made before this request, which a read by id finds
     * @param runs runs a call only the application's code decides, on its class path
     */
    public Verdicts(final Object body, final ChainRows rows, final MethodRuns runs) {
        this.body = body;
        this.context = new Context(rows, runs);
    }

    /**
     * @param path a way to an error site
     * @return whether it fires, is clear or is undecided for the body
     */
    public Verdict of(final PathTo path) {
        if (path.getConditions().stream().noneMatch(Verdicts::readsRequest)) {
            return Verdict.CLEAR;
        }
        final Evaluator evaluator = new Evaluator(body, context, Optional.empty());
        final Verdict verdict = of(path, evaluator);
        if (verdict != Verdict.UNDECIDED || evaluator.getKeyed().isEmpty()) {
            return verdict;
        }
        return forEachKey(path, evaluator.getKeyed().get(0));
    }

    /**
     * @param path a way to an error site
     * @return why it is undecided for the body, if it is: the cause of its first condition that can't be decided,
     *     for the first of the body's keys where it loops over them
     */
    public Optional<UndecidedCause> causeOf(final PathTo path) {
        if (of(path) != Verdict.UNDECIDED) {
            return Optional.empty();
        }
        final Evaluator unkeyed = new Evaluator(body, context, Optional.empty());
        new Conditions(unkeyed).all(path.getConditions());
        final Evaluator evaluator = unkeyed.getKeyed().isEmpty() ? unkeyed : new Evaluator(body, context,
                ((Map<?, ?>) unkeyed.getKeyed().get(0)).keySet().stream().findFirst().map(String::valueOf));
        return Optional.of(new Causes(evaluator).of(path.getConditions()));
    }

    /**
     * @param expression a value in a path's conditions
     * @return what it evaluates to for the body
     */
    public Value valueOf(final Expression expression) {
        return new Evaluator(body, context, Optional.empty()).of(expression);
    }

    private Verdict forEachKey(final PathTo path, final Object object) {
        final Set<Verdict> verdicts = EnumSet.noneOf(Verdict.class);
        for (final Object key : ((Map<?, ?>) object).keySet()) {
            verdicts.add(of(path, new Evaluator(body, context, Optional.of(String.valueOf(key)))));
        }
        if (verdicts.contains(Verdict.FIRES)) {
            return Verdict.FIRES;
        }
        return verdicts.contains(Verdict.UNDECIDED) ? Verdict.UNDECIDED : Verdict.CLEAR;
    }

    private static Verdict of(final PathTo path, final Evaluator evaluator) {
        return new Conditions(evaluator).all(path.getConditions())
                .map(holds -> holds ? Verdict.FIRES : Verdict.CLEAR)
                .orElse(Verdict.UNDECIDED);
    }

    private static boolean readsRequest(final Condition condition) {
        return condition.getLeft().readsParameters() || condition.getRight() != null
                && condition.getRight().readsParameters();
    }
}
