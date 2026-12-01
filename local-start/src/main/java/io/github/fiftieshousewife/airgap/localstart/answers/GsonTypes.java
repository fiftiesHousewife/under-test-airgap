package io.github.fiftieshousewife.airgap.localstart.answers;

import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.Collection;

// The types Gson reads, as GsonSamples needs them: a field's type with its class's type arguments put in for its type
// variables, wherever they are in it (List<T> in a Page<T> read as Page<Rate> becomes List<Rate>; a wildcard becomes
// its upper bound; a variable not given stays); whether a type is a list; a list's items' type; a type's arguments.
final class GsonTypes {

    private GsonTypes() {
    }

    // A field's type, as read for a type that may give its class's type arguments
    static Type of(final Field field, final Type owner) {
        if (!(owner instanceof ParameterizedType)) {
            return field.getGenericType();
        }
        return resolve(field.getGenericType(), new Given(field.getDeclaringClass().getTypeParameters(),
                ((ParameterizedType) owner).getActualTypeArguments()));
    }

    private static Type resolve(final Type type, final Given given) {
        if (type instanceof TypeVariable) {
            return given.argumentFor(type);
        }
        if (type instanceof ParameterizedType) {
            final Type[] each = ((ParameterizedType) type).getActualTypeArguments().clone();
            for (int i = 0; i < each.length; i++) {
                each[i] = resolve(each[i], given);
            }
            return TypeToken.getParameterized(((ParameterizedType) type).getRawType(), each).getType();
        }
        return other(type, given);
    }

    // An array of a generic type, a wildcard, or a type with no variables in it
    private static Type other(final Type type, final Given given) {
        if (type instanceof GenericArrayType) {
            return TypeToken.getArray(resolve(((GenericArrayType) type).getGenericComponentType(), given)).getType();
        }
        return type instanceof WildcardType ? resolve(((WildcardType) type).getUpperBounds()[0], given) : type;
    }

    static boolean isList(final Class<?> raw) {
        return raw.isArray() || Collection.class.isAssignableFrom(raw);
    }

    static Type itemOf(final Type type, final Class<?> raw) {
        if (type instanceof GenericArrayType) {
            return ((GenericArrayType) type).getGenericComponentType();
        }
        return raw.isArray() ? raw.getComponentType() : argument(type, 0);
    }

    static Type argument(final Type type, final int index) {
        return type instanceof ParameterizedType ? ((ParameterizedType) type).getActualTypeArguments()[index]
                : Object.class;
    }

    // A class's type variables and the arguments given for them
    private static final class Given {
        private final TypeVariable<?>[] variables;
        private final Type[] arguments;

        Given(final TypeVariable<?>[] variables, final Type[] arguments) {
            this.variables = variables.clone();
            this.arguments = arguments.clone();
        }

        Type argumentFor(final Type variable) {
            for (int i = 0; i < variables.length && i < arguments.length; i++) {
                if (variables[i].equals(variable)) {
                    return arguments[i];
                }
            }
            return variable;
        }
    }
}
