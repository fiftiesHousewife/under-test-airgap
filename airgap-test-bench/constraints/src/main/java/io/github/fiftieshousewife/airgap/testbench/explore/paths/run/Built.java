package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.objectweb.asm.Type;

// The object a recipe's part stands for, built on the application's class loader: a call run, a static field read,
// an object made with no arguments, a date, or a JSON value as the type wanted
final class Built {

    private final ClassLoader loader;

    Built(final ClassLoader loader) {
        this.loader = loader;
    }

    Object of(final Map<?, ?> recipe, final Class<?> wanted) throws RunFailed, MethodThrew {
        try {
            return part(recipe, wanted);
        } catch (InvocationTargetException threw) {
            throw new MethodThrew(threw.getCause());
        } catch (ReflectiveOperationException | IllegalArgumentException | ClassCastException unrun) {
            throw new RunFailed(unrun);
        }
    }

    private Object part(final Map<?, ?> recipe, final Class<?> wanted)
            throws ReflectiveOperationException, RunFailed, MethodThrew {
        if (recipe.containsKey("call")) {
            return called(recipe);
        }
        if (recipe.containsKey("field")) {
            return type(recipe.get("owner")).getField(String.valueOf(recipe.get("field"))).get(null);
        }
        if (recipe.containsKey("new")) {
            return type(recipe.get("new")).getConstructor().newInstance();
        }
        return recipe.containsKey("date") ? LocalDate.parse(String.valueOf(recipe.get("date")))
                : Conversions.to(recipe.get("value"), wanted, loader);
    }

    private Object called(final Map<?, ?> recipe) throws ReflectiveOperationException, RunFailed, MethodThrew {
        final Method method = method(type(recipe.get("owner")), String.valueOf(recipe.get("call")),
                String.valueOf(recipe.get("descriptor")));
        final Object on = Boolean.TRUE.equals(recipe.get("static")) ? null
                : of((Map<?, ?>) recipe.get("receiver"), method.getDeclaringClass());
        final List<?> arguments = (List<?>) recipe.get("arguments");
        final Object[] values = new Object[arguments.size()];
        for (int each = 0; each < values.length; each++) {
            values[each] = of((Map<?, ?>) arguments.get(each), method.getParameterTypes()[each]);
        }
        return method.invoke(on, values);
    }

    private Class<?> type(final Object internalName) throws ClassNotFoundException {
        return Class.forName(Type.getObjectType(String.valueOf(internalName)).getClassName(), true, loader);
    }

    private static Method method(final Class<?> owner, final String name, final String descriptor)
            throws RunFailed {
        for (final Method each : owner.getMethods()) {
            if (each.getName().equals(name) && Type.getMethodDescriptor(each).equals(descriptor)) {
                return each;
            }
        }
        throw new RunFailed(String.format(Locale.ROOT, "no public %s%s on %s", name, descriptor, owner.getName()));
    }
}
