package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.HashMap;
import java.util.Map;

/** A callee's term in its caller: each of the callee's parameters replaced by what the caller passed. */
public final class Renamed {

    private static final Map<Class<?>, Renaming> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(Param.class, (e, env, ignoredDepth) -> env.getOrDefault(((Param) e).getSlot(),
                new Unknown("arg" + ((Param) e).getSlot())));
        BY_KIND.put(Shared.class, (e, env, d) -> rename(((Shared) e).whole(), env, d + 1));
        BY_KIND.put(FieldRead.class, (e, env, d) -> new FieldRead(((FieldRead) e).getField(),
                rename(((FieldRead) e).getReceiver(), env, d + 1)));
        BY_KIND.put(CallTo.class, Renamed::call);
        BY_KIND.put(Operation.class, Renamed::operation);
        BY_KIND.put(Joined.class, (e, env, d) -> new Joined(((Joined) e).getRecipe(),
                Branches.each(((Joined) e).getParts(), x -> rename(x, env, d + 1))));
        BY_KIND.put(BodyRead.class, Renamed::body);
        BY_KIND.put(FirstItem.class, (e, env, d) -> new FirstItem(rename(((FirstItem) e).getOf(), env, d + 1)));
        BY_KIND.put(EachKey.class, (e, env, d) -> new EachKey(rename(((EachKey) e).getOf(), env, d + 1)));
        BY_KIND.put(LambdaOf.class, Renamed::lambda);
        BY_KIND.put(Collected.class, (e, env, d) -> new Collected(((Collected) e).getMade(),
                rename(((Collected) e).getElements(), env, d + 1)));
        BY_KIND.put(Merge.class, Renamed::merge);
    }

    private Renamed() {
    }

    /**
     * @param e a callee's term
     * @param env what the caller passed, by the callee's parameter slot
     * @param depth how deep in the term the change is
     * @return the term as the caller has it
     */
    public static Term rename(final Term e, final Map<Integer, Term> env, final int depth) {
        if (e == null || depth > 400) {
            return e;
        }
        return Terms.interned(BY_KIND.getOrDefault(e.getClass(), (x, ignoredEnv, ignoredDepth) -> x).of(e, env, depth));
    }

    private static Term call(final Term e, final Map<Integer, Term> env, final int depth) {
        final CallTo c = (CallTo) e;
        return c.toBuilder()
                .receiver(rename(c.getReceiver(), env, depth + 1))
                .arguments(Branches.each(c.getArguments(), x -> rename(x, env, depth + 1)))
                .build();
    }

    private static Term operation(final Term e, final Map<Integer, Term> env, final int depth) {
        final Operation o = (Operation) e;
        return new Operation(o.getOperator(), rename(o.getLeft(), env, depth + 1),
                rename(o.getRight(), env, depth + 1));
    }

    private static Term body(final Term e, final Map<Integer, Term> env, final int depth) {
        final BodyRead b = (BodyRead) e;
        return new BodyRead(rename(b.getName(), env, depth + 1), rename(b.getParent(), env, depth + 1), b.getHow());
    }

    private static Term lambda(final Term e, final Map<Integer, Term> env, final int depth) {
        final LambdaOf l = (LambdaOf) e;
        return l.toBuilder()
                .captured(Branches.each(l.getCaptured(), x -> rename(x, env, depth + 1)))
                .build();
    }

    private static Term merge(final Term e, final Map<Integer, Term> env, final int depth) {
        final Merge ph = (Merge) e;
        return new Merge(Branches.each(ph.getValues(), x -> rename(x, env, depth + 1)), ph.getWhen() == null ? null
                : Branches.whenEach(ph.getWhen(), c -> Terms.interned(c.on(rename(c.getLeft(), env, depth + 1),
                        rename(c.getRight(), env, depth + 1)))));
    }

    private interface Renaming {
        Term of(Term e, Map<Integer, Term> env, int depth);
    }
}
