package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Finds the value of an entity's field that passes a check (see {@link Guard}): for each candidate, an entity made
 * with its constructor taking nothing, which JPA requires every entity to have, holding the candidate in the field, is
 * put to the check; the first that passes it is the value. Only the entity's own code runs, on no row.
 */
@SuppressForbidden("Sets a private field of the application's entity, as the persistence provider itself does")
public final class InProcessPassingValues implements PassingValues {

    private final ClassLoader loader;

    /** @param loader a class loader of the application's class path */
    public InProcessPassingValues(final ClassLoader loader) {
        this.loader = loader;
    }

    @Override
    public Optional<String> valueFor(final Guard guard, final String field) {
        return passing(guard, field).map(value -> String.valueOf(stored(guard, field, value)));
    }

    // The value as the field's column holds it (see StoredValues)
    private Object stored(final Guard guard, final String field, final Object value) {
        try {
            return StoredValues.of(fieldOf(Class.forName(guard.getEntity(), false, loader), field), value);
        } catch (ReflectiveOperationException | LinkageError unusable) {
            return value;
        }
    }

    /**
     * The broad catch is deliberate: release 8 can't name InaccessibleObjectException, which setAccessible throws on
     * JDK 9 and later.
     *
     * @param guard the check
     * @param field the entity's field it reads
     * @return the first candidate that passes the check, as the field's type holds it; empty if none does
     */
    @SuppressFBWarnings(value = "DP_DO_INSIDE_DO_PRIVILEGED",
            justification = "No security manager runs the loop; doPrivileged is deprecated for removal")
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    public Optional<Object> passing(final Guard guard, final String field) {
        try {
            final Class<?> entity = Class.forName(guard.getEntity(), false, loader);
            final Constructor<?> made = entity.getDeclaredConstructor();
            made.setAccessible(true);
            final Field held = fieldOf(entity, field);
            held.setAccessible(true);
            final Method method = entity.getMethod(guard.getMethod());
            final EntityCheck check = new EntityCheck(made, held, method);
            return Candidates.with(guard.getCandidates(), held.getType()).stream()
                    .map(each -> Candidates.as(each, held.getType()))
                    .filter(Optional::isPresent).map(Optional::get)
                    .filter(value -> check.passes(value) == guard.isPasses()).findFirst();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unusable) {
            return Optional.empty();
        }
    }

    private static Field fieldOf(final Class<?> entity, final String name) throws NoSuchFieldException {
        for (Class<?> each = entity; each != null; each = each.getSuperclass()) {
            for (final Field field : each.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    return field;
                }
            }
        }
        throw new NoSuchFieldException(name);
    }

    // An entity made to put a value to the check
    private static final class EntityCheck {

        private final Constructor<?> made;
        private final Field held;
        private final Method check;

        EntityCheck(final Constructor<?> made, final Field held, final Method check) {
            this.made = made;
            this.held = held;
            this.check = check;
        }

        // The check's result on an entity holding the value; false if the check fails to run
        boolean passes(final Object value) {
            try {
                final Object entity = made.newInstance();
                held.set(entity, value);
                return Boolean.TRUE.equals(check.invoke(entity));
            } catch (InvocationTargetException | InstantiationException | IllegalAccessException failed) {
                return false;
            }
        }
    }
}
