package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;

// The body fields a check checks, as against those it only reads to find a row or to read another field in
final class CheckedFields {

    private static final List<String> FORMATS = Arrays.asList(NumberFormat.class.getPackage().getName() + ".",
            DateTimeFormatter.class.getPackage().getName() + ".");
    private final DbRows rows;

    CheckedFields(final DbRows rows) {
        this.rows = rows;
    }

    // The body fields a condition checks: those it reads other than as the keys of the rows it finds, or to make the
    // locale or the format another field is read in
    Set<String> of(final Condition own) {
        final Set<String> out = new HashSet<>();
        final Set<Term> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        checked(own.getLeft(), out, seen);
        checked(own.getRight(), out, seen);
        return withoutHolders(out);
    }

    // The fields less those that only hold another, as a list holds its items' fields
    static Set<String> withoutHolders(final Set<String> fields) {
        return fields.stream()
                .filter(f -> fields.stream().noneMatch(g -> g.startsWith(f + "[]") || g.startsWith(f + ".")))
                .collect(Collectors.toSet());
    }

    private void checked(final Term t, final Set<String> out, final Set<Term> seen) {
        if (t == null || !seen.add(t) || isSkipped(t)) {
            return;
        }
        final List<Term> parts = partsOf(t);
        if (parts.isEmpty()) {
            out.addAll(t.fields());
        }
        parts.forEach(p -> checked(p, out, seen));
    }

    // A shared term's parts are the term it is made from and the values given for its slots, as making it whole
    // copies every term in it
    private static List<Term> partsOf(final Term t) {
        if (!(t instanceof Shared)) {
            return Terms.parts(t);
        }
        final Shared shared = (Shared) t;
        final List<Term> parts = new ArrayList<>(Collections.singletonList(shared.getOf()));
        if (shared.getEnv() != null) {
            parts.addAll(shared.getEnv().values());
        }
        return parts;
    }

    private boolean isSkipped(final Term t) {
        return t instanceof CallTo && (rows.isFind((CallTo) t) || isFormat(t));
    }

    private static boolean isFormat(final Term t) {
        if (!(t instanceof CallTo) || ((CallTo) t).getDescriptor() == null) {
            return false;
        }
        final String made = Type.getReturnType(((CallTo) t).getDescriptor()).getClassName();
        return Locale.class.getName().equals(made) || FORMATS.stream().anyMatch(made::startsWith);
    }
}
