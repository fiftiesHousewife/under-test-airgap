package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

// The fields a Struts 2 action reads: its own class's setters and, for a ModelDriven action, whose request fields go
// to a model object first, the model class's setters too. The model's class is ModelDriven's type argument, followed
// through the classes the action extends, as in UserAction extends BaseAction<User> implements ModelDriven<T>.
final class StrutsModels {

    private static final String MODEL_DRIVEN = "ModelDriven";

    private StrutsModels() {
    }

    static List<String> fieldsOf(final Class<?> action) {
        final TreeSet<String> fields = new TreeSet<>(HandlerFields.setters(action));
        final Class<?> model = modelOf(action);
        if (model != null) {
            fields.addAll(HandlerFields.setters(model));
        }
        return new ArrayList<>(fields);
    }

    static Class<?> modelOf(final Class<?> action) {
        final Map<TypeVariable<?>, Type> bound = new HashMap<>();
        for (Class<?> type = action; type != null; type = type.getSuperclass()) {
            final Type model = modelDeclaredBy(type);
            if (model != null) {
                return classOf(model, bound);
            }
            bind(type.getGenericSuperclass(), bound);
        }
        return null;
    }

    private static Type modelDeclaredBy(final Class<?> type) {
        for (final Type each : type.getGenericInterfaces()) {
            if (each instanceof ParameterizedType && isModelDriven((ParameterizedType) each)) {
                return ((ParameterizedType) each).getActualTypeArguments()[0];
            }
        }
        return null;
    }

    private static boolean isModelDriven(final ParameterizedType type) {
        return ((Class<?>) type.getRawType()).getSimpleName().equals(MODEL_DRIVEN);
    }

    // Records what each type parameter of a class's superclass stands for, as the class names it
    private static void bind(final Type superclass, final Map<TypeVariable<?>, Type> bound) {
        if (superclass instanceof ParameterizedType) {
            final ParameterizedType generic = (ParameterizedType) superclass;
            final TypeVariable<?>[] parameters = ((Class<?>) generic.getRawType()).getTypeParameters();
            for (int index = 0; index < parameters.length; index++) {
                bound.put(parameters[index], generic.getActualTypeArguments()[index]);
            }
        }
    }

    private static Class<?> classOf(final Type type, final Map<TypeVariable<?>, Type> bound) {
        Type resolved = type;
        while (resolved instanceof TypeVariable && bound.containsKey(resolved)) {
            resolved = bound.get(resolved);
        }
        if (resolved instanceof ParameterizedType) {
            resolved = ((ParameterizedType) resolved).getRawType();
        }
        return resolved instanceof Class ? (Class<?>) resolved : null;
    }
}
