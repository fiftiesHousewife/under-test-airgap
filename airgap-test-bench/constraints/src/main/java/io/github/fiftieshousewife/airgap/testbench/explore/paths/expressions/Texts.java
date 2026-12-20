package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The text an expression makes, as an error code is read: constant text as it is, the parts no constant gives as
 * {@code *}. Text joined by the JDK's concatenation, or by a chain of {@code StringBuilder.append} calls, is read part
 * by part. A class's name is shown without its package.
 */
public final class Texts {

    private static final String UNKNOWN = "*";
    private static final String BUILDER = "java/lang/StringBuilder";

    private Texts() {
    }

    /**
     * @param internalName a class's internal name
     * @return its name without its package
     */
    public static String simple(final String internalName) {
        return internalName.substring(internalName.lastIndexOf('/') + 1);
    }

    /**
     * @param expression what to read
     * @return its text, with {@code *} for each part only the request decides
     */
    public static String of(final Expression expression) {
        if (expression instanceof Constant) {
            final Object held = ((Constant) expression).getHeld();
            return held == null ? UNKNOWN : String.valueOf(held);
        }
        if (expression instanceof Concat) {
            return joined((Concat) expression);
        }
        return expression instanceof CallOf ? built((CallOf) expression) : UNKNOWN;
    }

    private static String built(final CallOf call) {
        return isBuilt(call) ? appended(call) : UNKNOWN;
    }

    private static String joined(final Concat concat) {
        final StringBuilder text = new StringBuilder();
        int part = 0;
        for (final char each : concat.getRecipe().toCharArray()) {
            final boolean placed = each == Concat.PART && part < concat.getParts().size();
            text.append(placed ? of(concat.getParts().get(part++)) : String.valueOf(each));
        }
        return text.toString();
    }

    private static boolean isBuilt(final CallOf call) {
        return BUILDER.equals(call.getOwner()) && "toString".equals(call.getName());
    }

    private static String appended(final CallOf toString) {
        final List<Expression> parts = new ArrayList<>();
        Expression at = toString.getReceiver();
        while (at instanceof CallOf && "append".equals(((CallOf) at).getName())) {
            parts.add(((CallOf) at).getArguments().get(0));
            at = ((CallOf) at).getReceiver();
        }
        Collections.reverse(parts);
        final StringBuilder text = new StringBuilder();
        parts.forEach(part -> text.append(of(part)));
        return text.toString();
    }
}
