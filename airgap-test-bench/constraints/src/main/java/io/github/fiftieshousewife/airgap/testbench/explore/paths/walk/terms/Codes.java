package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.List;
import java.util.stream.Collectors;

/** An error site's code as text: what is known of it, with {@code *} for each part only known at run time. */
public final class Codes {

    private static final Pattern FIRST_PART = Pattern.compile("[A-Za-z][\\w\\-\\[\\]]*");
    private static final Pattern PART = Pattern.compile("[\\w\\-\\[\\]]+");

    private Codes() {
    }

    /**
     * @return its text
     */
    public static String render(final Term e) {
        if (e instanceof Const) {
            final Object v = ((Const) e).getValue();
            return v instanceof String ? (String) v : String.valueOf(v);
        }
        if (e instanceof Joined) {
            return joined((Joined) e);
        }
        if (e instanceof Merge) {
            return merged((Merge) e);
        }
        return "*";
    }

    /**
     * @return whether it reads as a message code, such as {@code error.msg.client.id.invalid}
     */
    public static boolean isCode(final String s) {
        final String[] parts = s.split("\\.", -1);
        return parts.length > 1 && FIRST_PART.matcher(parts[0]).matches()
                && Arrays.stream(parts).skip(1).allMatch(p -> PART.matcher(p).matches());
    }

    private static String joined(final Joined c) {
        final String[] pieces = c.getRecipe().split("\u0001", -1);
        final StringBuilder out = new StringBuilder(pieces[0]);
        for (int i = 1; i < pieces.length; i++) {
            out.append(i - 1 < c.getParts().size() ? render(c.getParts().get(i - 1)) : "*").append(pieces[i]);
        }
        return out.toString();
    }

    private static String merged(final Merge m) {
        final List<String> rs = m.getValues().stream()
                .map(Codes::render)
                .filter(r -> !"*".equals(r))
                .distinct()
                .collect(Collectors.toList());
        return rs.size() == 1 ? rs.get(0) : "*";
    }
}
