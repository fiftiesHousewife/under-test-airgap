package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// What a condition says about a row or a body field: the field a value is as sent, the find it
// holds for when no row is found, and the field it holds for when the body leaves it out
public final class RowTerms {

    private static final Set<String> UNWRAPS =
            new HashSet<>(Arrays.asList("orElseThrow", "get", "orElse", "orElseGet"));

    private RowTerms() {
    }

    // The body field a value is, as it is: read from the body, or merged with no other value than null
    static String asSent(final Term t) {
        if (t instanceof BodyRead) {
            return "has".equals(((BodyRead) t).getHow()) ? null : BodyPaths.path((BodyRead) t);
        }
        final List<Term> values = t instanceof Merge ? nonNull(((Merge) t).getValues()) : Collections.emptyList();
        return values.size() == 1 ? asSent(values.get(0)) : null;
    }

    // The values a merge may take other than null
    static List<Term> nonNull(final List<Term> values) {
        return values.stream()
                .filter(v -> !(v instanceof Const) || ((Const) v).getValue() != null)
                .collect(Collectors.toList());
    }

    // The row a find gives: the find itself, taken out of its Optional, or merged with nothing but null
    static boolean isRow(final Term t, final Predicate<CallTo> finds) {
        if (t instanceof Merge) {
            final List<Term> values = nonNull(((Merge) t).getValues());
            return !values.isEmpty() && values.stream().allMatch(v -> isRow(v, finds));
        }
        if (!(t instanceof CallTo)) {
            return false;
        }
        final CallTo call = (CallTo) t;
        return isUnwrap(call) ? isRow(call.getReceiver(), finds) : finds.test(call);
    }

    private static boolean isUnwrap(final CallTo call) {
        return UNWRAPS.contains(call.getName()) && call.getReceiver() != null;
    }

    // The find a condition holds for when it found no row: its isEmpty(), its isPresent() false, or it null
    static Term missingRow(final Condition c) {
        if (isNull(c.getRight())) {
            return "==".equals(c.getOperator()) ? c.getLeft() : null;
        }
        return c.getLeft() instanceof CallTo && c.getRight() instanceof Const ? emptied((CallTo) c.getLeft(), holds(c))
                : null;
    }

    private static Term emptied(final CallTo call, final boolean holds) {
        return isEmptyCheck(call, holds) && call.getArguments().isEmpty() ? call.getReceiver() : null;
    }

    // The field a condition holds for when the body leaves it out: the field null, not present, or found as nothing
    static String requiredField(final Condition c) {
        if (!"==".equals(c.getOperator()) || !(c.getRight() instanceof Const)) {
            return null;
        }
        return isNull(c.getRight()) ? sentOrFoundBy(c.getLeft()) : notPresent(c);
    }

    // The field a condition reads as not present in the body
    private static String notPresent(final Condition c) {
        return isZero(((Const) c.getRight()).getValue()) && isPresence(c.getLeft())
                ? BodyPaths.path((BodyRead) c.getLeft()) : null;
    }

    private static boolean isPresence(final Term t) {
        return t instanceof BodyRead && "has".equals(((BodyRead) t).getHow());
    }

    // The outcome that keeps a condition against zero from holding, as the site fires when it holds
    static boolean isTrue(final Condition c) {
        return againstZero(c) && "==".equals(c.getOperator());
    }

    static boolean againstZero(final Condition c) {
        return c.getRight() instanceof Const && isZero(((Const) c.getRight()).getValue());
    }

    static boolean isZero(final Object v) {
        return v instanceof Number && ((Number) v).doubleValue() == 0 || Boolean.FALSE.equals(v);
    }

    private static String sentOrFoundBy(final Term t) {
        final String sent = asSent(t);
        if (sent != null || !(t instanceof Merge)) {
            return sent;
        }
        final List<Term> values = nonNull(((Merge) t).getValues());
        return values.size() == 1 && values.get(0) instanceof CallTo
                ? ((CallTo) values.get(0)).getArguments()
                        .stream()
                        .map(RowTerms::asSent)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(null)
                : null;
    }

    private static boolean isNull(final Term t) {
        return t instanceof Const && ((Const) t).getValue() == null;
    }

    private static boolean holds(final Condition c) {
        return "==".equals(c.getOperator()) != isZero(((Const) c.getRight()).getValue());
    }

    private static boolean isEmptyCheck(final CallTo call, final boolean holds) {
        return "isEmpty".equals(call.getName()) && holds || "isPresent".equals(call.getName()) && !holds;
    }

    // Only a condition on the body is asked about: one on anything else is taken to be able to hold
    static boolean isOnBody(final Condition c) {
        final Set<String> fields = new TreeSet<>();
        BodyPaths.collect(c.getLeft(), fields, 0);
        BodyPaths.collect(c.getRight(), fields, 0);
        return !fields.isEmpty();
    }
}
