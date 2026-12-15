package io.github.fiftieshousewife.airgap.agent.start;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import net.bytebuddy.description.type.TypeDefinition;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

// Matches a type that is, or extends or implements, one of the types named, as Byte Buddy's hasSuperType does, but
// from each super type's name alone, without resolving its generic signature, and once for each class as it loads:
// Byte Buddy gives every hook's matcher the same description of the class, so the names read for the first matcher
// serve the rest. The class last read is held weakly, so it keeps no class loader. A JDK type's own super types are
// read only in the JDK's packages of JDBC types: the hooks look for no other JDK type, and reading java.lang.Object
// and the like through each application class loader is most of what the matching costs.
final class SuperTypes extends ElementMatcher.Junction.AbstractBase<TypeDescription> {

    private static final ThreadLocal<Read> LAST = new ThreadLocal<>();
    private static final Pattern JDK = Pattern.compile("^(?:java|javax|jdk|sun)\\.");
    private static final Pattern JDK_JDBC = Pattern.compile("^(?:java\\.sql|javax\\.sql|sun\\.jdbc)\\.");

    private final Set<String> names;

    private SuperTypes(final Set<String> names) {
        this.names = names;
    }

    static SuperTypes named(final String... names) {
        return new SuperTypes(Collections.unmodifiableSet(new HashSet<>(Arrays.asList(names))));
    }

    @Override
    public boolean matches(final TypeDescription type) {
        return !Collections.disjoint(names, of(type));
    }

    // The names of the type and every type it extends or implements
    private static Set<String> of(final TypeDescription type) {
        final Read last = LAST.get();
        if (last != null && last.type.get() == type) {
            return last.names;
        }
        final Set<String> all = new HashSet<>();
        collect(type, all);
        LAST.set(new Read(type, all));
        return all;
    }

    private static void collect(final TypeDefinition type, final Set<String> into) {
        if (type == null) {
            return;
        }
        final TypeDescription erasure = type.asErasure();
        if (into.add(erasure.getName()) && mayLeadToAHook(erasure.getName())) {
            collectAbove(erasure, into);
        }
    }

    private static void collectAbove(final TypeDescription type, final Set<String> into) {
        collect(type.getSuperClass(), into);
        for (final TypeDescription each : type.getInterfaces().asErasures()) {
            collect(each, into);
        }
    }

    private static boolean mayLeadToAHook(final String name) {
        return !JDK.matcher(name).find() || JDK_JDBC.matcher(name).find();
    }

    private static final class Read {

        private final WeakReference<TypeDescription> type;
        private final Set<String> names;

        Read(final TypeDescription type, final Set<String> names) {
            this.type = new WeakReference<>(type);
            this.names = names;
        }
    }
}
