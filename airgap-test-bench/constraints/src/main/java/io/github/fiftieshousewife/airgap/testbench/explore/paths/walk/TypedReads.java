package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading.Failure;
import io.github.fiftieshousewife.airgap.testbench.types.TextParses;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;

// The reads of the request's body as a JSON type, each a site reached when the value is of another type
final class TypedReads {

    static final Map<String, String> TYPED = typedReads();

    private final MethodWalk w;
    private final Map<Integer, Map.Entry<String, Term>> reads = new TreeMap<>();

    TypedReads(final MethodWalk w) {
        this.w = w;
    }

    void add(final int at, final String type, final Term read) {
        reads.putIfAbsent(at, new SimpleImmutableEntry<>(type, read));
    }

    // A read of a body's member as a JSON type, failing where the member is of another: a number's with a number
    // format exception, an object's or an array's with an illegal state exception, as Gson's do. Or a parse of a text
    // the body may give, below the handler a parameter, failing as the JDK's parse does where the text isn't the kind
    Failure failure(final int i, final MethodInsnNode mi) {
        final String parsed = TextParses.kindOf(mi.owner, mi.name, mi.desc);
        if (parsed != null) {
            return parse(i, mi, parsed);
        }
        final String type = TYPED.get(mi.name);
        if (type == null) {
            return null;
        }
        final Invocation c = new Invocation(w.values, i, mi);
        return isTypedRead(c) ? failing(type, c.receiver,
                "number".equals(type) ? "java/lang/NumberFormatException" : "java/lang/IllegalStateException") : null;
    }

    // The parse itself is the condition, so a judge runs it, with any format it is given
    private Failure parse(final int i, final MethodInsnNode mi, final String kind) {
        final List<Term> args = w.values.args(i, mi.desc);
        if (!BodyPaths.mentionsBody(args.get(0)) && !w.sites.mayBeAbsent(args.get(0))) {
            return null;
        }
        final Term call = CallTo.builder()
                .owner(mi.owner)
                .name(mi.name)
                .descriptor(mi.desc)
                .receiver(mi.getOpcode() == Opcodes.INVOKESTATIC ? null : w.values.top(i, args.size()))
                .arguments(args)
                .build();
        return new Failure(new Condition("throws", call, new Const(kind)), new Condition("returns", call,
                new Const(kind)), TextParses.thrownBy(mi.owner, mi.name));
    }

    private static Failure failing(final String kind, final Term value, final String thrown) {
        return new Failure(new Condition("not " + kind, value, null), new Condition("is " + kind, value, null), thrown);
    }

    private static boolean isTypedRead(final Invocation c) {
        return c.hasNoArguments() && CallValues.isItem(c.receiver) && c.isJson();
    }

    void addSites() {
        if (w.g.summaries.readingPaths) {
            reads.forEach(this::addSite);
        }
    }

    private void addSite(final int at, final Map.Entry<String, Term> typed) {
        final Term read = typed.getValue();
        final Site site = Site.builder()
                .where(w.where(at))
                .place(w.place(at))
                .kind("wrong type")
                .code(new Const("type." + typed.getKey()))
                .arguments(Collections.singletonList(read))
                .build();
        for (final List<Condition> conj : w.reaching.reach(at)) {
            final List<Condition> all = new ArrayList<>(conj);
            all.add(new Condition("not " + typed.getKey(), read, null));
            w.sites.add(new PathTo(all, site));
        }
    }

    private static Map<String, String> typedReads() {
        final Map<String, String> typed = new HashMap<>();
        typed.put("getAsJsonObject", "object");
        typed.put("getAsJsonArray", "array");
        typed.put("getAsLong", "number");
        typed.put("getAsInt", "number");
        typed.put("getAsBigDecimal", "number");
        return typed;
    }
}
