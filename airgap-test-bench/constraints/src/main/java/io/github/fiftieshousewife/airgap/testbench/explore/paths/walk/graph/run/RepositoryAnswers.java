package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import org.objectweb.asm.Type;

// Each call on an application's repository in a condition the judge leaves undecided, answered, as library calls on
// constants a judge can run, with what its query found in a request the explorer sent: a row, as an optional or
// object present, a list of as many, or true; or none, as an empty optional or list, false or 0, or null. A count or
// other number found, and a call no recorded query is matched to, stay undecided. A condition that reads the body is
// left as it is, as the body choice picks its values; it is to be decided by the query run again on H2 with the next
// body's values (see the explorer's new core plan). Each part is answered once, however often a term shares it
final class RepositoryAnswers {

    private static final List<String> COLLECTIONS = Arrays.asList("java/util/List", "java/util/Collection",
            "java/util/Set", "java/lang/Iterable");
    private static final String OPTIONAL = "java/util/Optional";
    private static final Const ROW = new Const("row");
    private static final Term NO_ROW = library(OPTIONAL, "ofNullable", "(Ljava/lang/Object;)Ljava/util/Optional;")
            .toBuilder()
            .arguments(Collections.singletonList(new Const(null)))
            .build();
    private static final Term A_ROW = library(OPTIONAL, "of", "(Ljava/lang/Object;)Ljava/util/Optional;")
            .toBuilder()
            .arguments(Collections.singletonList(ROW))
            .build();
    private static final CallTo N_COPIES = library("java/util/Collections", "nCopies",
            "(ILjava/lang/Object;)Ljava/util/List;");
    private static final Term NO_ROWS = copies(0);

    private final Map<Term, Term> byPart = new IdentityHashMap<>();
    private final RowsFound found;

    private RepositoryAnswers(final RowsFound found) {
        this.found = found;
    }

    static Condition answered(final Condition c, final RowsFound found) {
        if (c == null || readsBody(c) || !calls(c.getLeft()) && !calls(c.getRight())) {
            return c;
        }
        final RepositoryAnswers a = new RepositoryAnswers(found);
        return c.on(a.answer(c.getLeft()), a.answer(c.getRight()));
    }

    private static boolean readsBody(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight());
    }

    private static boolean calls(final Term t) {
        return t != null && t.callsRepository();
    }

    private Term answer(final Term t) {
        if (!calls(t)) {
            return t;
        }
        final Term known = byPart.get(t);
        if (known != null) {
            return known;
        }
        final Term out = answerOnce(t);
        byPart.put(t, out);
        return out;
    }

    private Term answerOnce(final Term t) {
        if (t instanceof CallTo && ((CallTo) t).isOnRepository()) {
            final OptionalInt rows = found.of((CallTo) t);
            return rows.isPresent() ? answerWith(rows.getAsInt(), (CallTo) t) : t;
        }
        return t instanceof Shared ? answer(((Shared) t).whole()) : t.withParts(this::answer);
    }

    private static Term answerWith(final int rows, final CallTo call) {
        final Type returned = Type.getReturnType(call.getDescriptor());
        return rows > 0 ? rowsOf(returned, rows, call) : nothing(returned);
    }

    // As a library's call, which the evaluator runs, as a constant can hold only text, numbers and the like
    private static Term nothing(final Type returned) {
        if (returned.getSort() != Type.OBJECT) {
            return new Const(returned.getSort() == Type.ARRAY ? null : 0);
        }
        final String name = returned.getInternalName();
        if (OPTIONAL.equals(name)) {
            return NO_ROW;
        }
        return COLLECTIONS.contains(name) ? NO_ROWS : new Const(null);
    }

    private static Term rowsOf(final Type returned, final int rows, final Term call) {
        if (returned.getSort() == Type.BOOLEAN) {
            return new Const(1);
        }
        return returned.getSort() == Type.OBJECT ? objectOf(returned.getInternalName(), rows) : call;
    }

    private static Term objectOf(final String name, final int rows) {
        if (OPTIONAL.equals(name)) {
            return A_ROW;
        }
        return COLLECTIONS.contains(name)
                ? copies(rows)
                : new Made(name, -1);
    }

    private static Term copies(final int rows) {
        return N_COPIES.toBuilder().arguments(Arrays.asList(new Const(rows), ROW)).build();
    }

    private static CallTo library(final String owner, final String name, final String descriptor) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor(descriptor)
                .arguments(Collections.emptyList())
                .build();
    }
}
