package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Type;

// TODO: a stub, to be replaced by the stand-in database deciding each such gate by SQL: the statement a request ran
// at the call, recorded by the agent, run again on H2 with the body's values (see the explorer's new core plan).
// Until then each call on an application's repository in a condition answers "found nothing": an empty optional or
// collection, false or 0 for a primitive, and null for anything else, so a gate on a row that must exist is decided
// on the side where none does. Only where the judge leaves it undecided and it doesn't read the body. Each part is
// answered once, however often a term shares it
final class FoundNothing {

    private static final List<String> COLLECTIONS = Arrays.asList("java/util/List", "java/util/Collection",
            "java/util/Set", "java/lang/Iterable");
    private static final Term NO_ROW = emptyFrom("java/util/Optional", "empty", "()Ljava/util/Optional;");
    private static final Term NO_ROWS = emptyFrom("java/util/Collections", "emptyList", "()Ljava/util/List;");

    private final Map<Term, Term> byPart = new IdentityHashMap<>();

    private FoundNothing() {
    }

    // Unchanged where it reads the body, whose values the body choice picks to name a row that exists
    static Condition answered(final Condition c) {
        if (c == null || readsBody(c) || !calls(c.getLeft()) && !calls(c.getRight())) {
            return c;
        }
        final FoundNothing f = new FoundNothing();
        return c.on(f.answer(c.getLeft()), f.answer(c.getRight()));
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
            return nothing(Type.getReturnType(((CallTo) t).getDescriptor()));
        }
        return t instanceof Shared ? answer(((Shared) t).whole()) : t.withParts(this::answer);
    }

    // As a library's call, which the evaluator runs, as a constant can hold only text, numbers and the like
    private static Term nothing(final Type returned) {
        if (returned.getSort() != Type.OBJECT) {
            return new Const(returned.getSort() == Type.ARRAY ? null : 0);
        }
        final String name = returned.getInternalName();
        if ("java/util/Optional".equals(name)) {
            return NO_ROW;
        }
        return COLLECTIONS.contains(name) ? NO_ROWS : new Const(null);
    }

    private static Term emptyFrom(final String owner, final String name, final String descriptor) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor(descriptor)
                .arguments(Collections.emptyList())
                .build();
    }
}
