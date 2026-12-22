package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** What a term depends on: only the handler's own object and constants, or the parameters of the method it is in. */
public final class Receivers {

    private static final Map<Class<?>, Predicate<Term>> ON_RECEIVER = new HashMap<>();
    private static final Map<Class<?>, BiPredicate<Term, Integer>> ON_PARAMETERS = new HashMap<>();

    static {
        ON_RECEIVER.put(Const.class, ignoredTerm -> true);
        ON_RECEIVER.put(FieldRead.class, e -> ((FieldRead) e).getReceiver().equals(new Param(0))
                || onReceiverOnly(((FieldRead) e).getReceiver()));
        ON_RECEIVER.put(Merge.class, Receivers::mergeOnReceiver);
        ON_RECEIVER.put(Operation.class, Receivers::operationOnReceiver);
        ON_RECEIVER.put(Joined.class, e -> ((Joined) e).getParts().stream()
                .allMatch(x -> onReceiverOnly(x) || x instanceof Param));
        ON_PARAMETERS.put(Param.class, (ignoredTerm, ignoredDepth) -> true);
        ON_PARAMETERS.put(Shared.class, (e, ignoredDepth) -> !((Shared) e).getFree().isEmpty());
        ON_PARAMETERS.put(FieldRead.class, (e, d) -> onParameters(((FieldRead) e).getReceiver(), d + 1));
        ON_PARAMETERS.put(CallTo.class, Receivers::callOnParameters);
        ON_PARAMETERS.put(Operation.class, (e, d) -> onParameters(((Operation) e).getLeft(), d + 1)
                || onParameters(((Operation) e).getRight(), d + 1));
        ON_PARAMETERS.put(Merge.class, Receivers::mergeOnParameters);
        ON_PARAMETERS.put(Collected.class, (e, d) -> onParameters(((Collected) e).getElements(), d + 1));
    }

    private Receivers() {
    }

    /**
     * @return whether it holds only constants and what the handler's own object holds
     */
    public static boolean onReceiverOnly(final Term e) {
        return e != null && ON_RECEIVER.getOrDefault(e.getClass(), ignoredTerm -> false).test(e);
    }

    /**
     * @param depth how deep in the term the search is
     * @return whether it reads a parameter of the method it is in
     */
    public static boolean onParameters(final Term e, final int depth) {
        if (e == null || depth > 12) {
            return false;
        }
        return ON_PARAMETERS.getOrDefault(e.getClass(), (ignoredTerm, ignoredDepth) -> false).test(e, depth);
    }

    /**
     * @param r a term a callee returns
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return whether it is worth keeping in the caller rather than leaving opaque: it reads the body or the
     *     receiver, is a parameter or a part of one, or is computed from the parameters, or from constants and what
     *     the receiver holds, by calls outside the application
     */
    public static boolean worthLifting(final Term r, final Predicate<String> isApplication) {
        return BodyPaths.mentionsBody(r) || onReceiverOnly(r) || isParameterOrPart(r) || byLibrary(r, isApplication);
    }

    private static boolean byLibrary(final Term r, final Predicate<String> isApplication) {
        return new LibraryTerms(isApplication, Receivers::anySlot).computes(r) || libraryOnReceiver(r, isApplication);
    }

    // A call outside the application on constants and what the receiver holds, such as a constant's equalsIgnoreCase
    // of one of the receiver's fields
    private static boolean libraryOnReceiver(final Term r, final Predicate<String> isApplication) {
        if (!(r instanceof CallTo) || isApplication.test(((CallTo) r).getOwner())) {
            return false;
        }
        final CallTo c = (CallTo) r;
        return Stream.concat(Stream.of(c.getReceiver()).filter(Objects::nonNull), c.getArguments().stream())
                .allMatch(x -> onReceiverOnly(x) || libraryOnReceiver(x, isApplication));
    }

    private static boolean isParameterOrPart(final Term r) {
        return r instanceof Param || r instanceof Joined || r instanceof FirstItem || isListOfParameters(r);
    }

    private static boolean isListOfParameters(final Term r) {
        return r instanceof Collected && onParameters(r, 0);
    }

    private static boolean mergeOnReceiver(final Term e) {
        final List<Term> xs = ((Merge) e).getValues();
        return xs.stream().allMatch(Receivers::onReceiverOnly) && xs.stream().anyMatch(x -> !(x instanceof Const));
    }

    private static boolean operationOnReceiver(final Term e) {
        final Operation o = (Operation) e;
        return onReceiverOnly(o.getLeft()) && (o.getRight() == null || onReceiverOnly(o.getRight()));
    }

    private static boolean callOnParameters(final Term e, final int depth) {
        final CallTo c = (CallTo) e;
        return onParameters(c.getReceiver(), depth + 1)
                || c.getArguments().stream().anyMatch(x -> onParameters(x, depth + 1));
    }

    private static boolean mergeOnParameters(final Term e, final int depth) {
        final Merge p = (Merge) e;
        return p.getValues().stream().anyMatch(x -> onParameters(x, depth + 1))
                || Branches.whenParts(p).stream().anyMatch(x -> onParameters(x, depth + 1));
    }

    private static boolean anySlot(final int slot) {
        return slot >= 0;
    }
}
