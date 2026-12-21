package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Type;

// The application's objects made and read by reflection: an object made by its constructor, a field of an object or
// of a class, and a class loaded for a helper the solve cannot make
@SuppressForbidden("Makes and reads the application's own objects, private members included, as the code the solve"
        + " follows does")
public final class Instances {

    private final Reflecting reflecting;
    private final Walker walker;
    private final Reflections lasting;

    Instances(final Reflecting reflecting, final Walker walker, final Reflections lasting) {
        this.reflecting = reflecting;
        this.walker = walker;
        this.lasting = lasting;
    }

    /** @return the class as the application loads it, or empty when it can't */
    public Optional<Class<?>> loaded(final String className) {
        try {
            return Optional.of(Class.forName(className, false, reflecting.app));
        } catch (ClassNotFoundException | LinkageError notLoaded) {
            return Optional.empty();
        }
    }

    public Object construct(final String owner, final String desc, final List<Object> args) {
        try {
            final Class<?> k = Class.forName(owner.replace('/', '.'), false, reflecting.app);
            for (final Constructor<?> made : k.getDeclaredConstructors()) {
                if (Type.getConstructorDescriptor(made).equals(desc)) {
                    made.setAccessible(true);
                    return made.newInstance(reflecting.convert(made.getParameterTypes(), args));
                }
            }
        } catch (InvocationTargetException x) {
            return reflecting.blockedWrites.outcome(Terms.simple(owner) + ".<init>", x.getCause());
        } catch (Throwable t) {
            return Outcomes.UNKNOWN;
        }
        return Outcomes.UNKNOWN;
    }

    @SuppressFBWarnings(value = {"DP_DO_INSIDE_DO_PRIVILEGED", "REFLF_REFLECTION_MAY_INCREASE_ACCESSIBILITY_OF_FIELD"},
            justification = "The test bench runs the application with no security manager; the solve reads the"
                    + " application's own fields")
    public Object field(final Object given, final String name) {
        final Object recv = Reflected.target(given);
        for (Class<?> k = recv.getClass(); k != null; k = k.getSuperclass()) {
            try {
                final Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(recv);
            } catch (NoSuchFieldException e) {
                continue;
            } catch (Throwable t) {
                return Outcomes.UNKNOWN;
            }
        }
        return Outcomes.UNKNOWN;
    }

    @SuppressFBWarnings(value = "DP_DO_INSIDE_DO_PRIVILEGED",
            justification = "The test bench runs the application with no security manager; the solve reads the"
                    + " application's own fields")
    public Object staticField(final StaticRead read) {
        try {
            final Class<?> k = Class.forName(read.getOwner().replace('/', '.'), true, reflecting.app);
            final Field f = k.getDeclaredField(read.getField());
            f.setAccessible(true);
            return f.get(null);
        } catch (Throwable t) {
            return lasting.staticSets.computeIfAbsent(read.getOwner() + "." + read.getField(),
                    ignoredKey -> StaticTexts.of(walker, read));
        }
    }

    // Outside the application a fresh helper was made here; inside it, an unknown receiver stays unknown once its
    // class is loaded
    public Object onFresh(final String owner) {
        try {
            Class.forName(owner.replace('/', '.'), true, reflecting.app);
        } catch (Throwable t) {
            return Outcomes.UNKNOWN;
        }
        return Outcomes.UNKNOWN;
    }
}
