package io.github.fiftieshousewife.airgap.localstart.answers;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Builds JSON for a type the way Gson reads it: each field of the class and its parents but static and transient
// ones, by its @SerializedName or its own name; one item in each list, one entry in each map; a value that goes round
// to a type already being built is left null, as is anything deeper than TreeSamples.DEEPEST. Each field is kept only
// if Gson reads it back, else null, else it is left out; the answer is kept only if Gson reads it back as the type,
// otherwise an empty object or list, if those read back. One instance builds one answer.
final class GsonSamples {

    private final Gson gson;
    private final Set<Class<?>> open = new HashSet<>();

    GsonSamples(final Gson gson) {
        this.gson = gson;
    }

    // Returns JSON Gson reads back as the type, or null if none was found
    JsonElement of(final Type type) {
        final JsonElement built = sample(type, "value", 0);
        if (readsBack(built, type)) {
            return built;
        }
        final JsonElement empty = GsonTypes.isList(TypeToken.get(type).getRawType()) ? new JsonArray()
                : new JsonObject();
        return readsBack(empty, type) ? empty : null;
    }

    private JsonElement sample(final Type type, final String name, final int depth) {
        final Class<?> raw = TypeToken.get(type).getRawType();
        final Object example = Examples.of(raw, name);
        if (example != null) {
            return written(example);
        }
        return depth > TreeSamples.DEEPEST || open.contains(raw) ? JsonNull.INSTANCE : structure(type, raw, depth);
    }

    // A map with one entry, a list with one item, or an object
    private JsonElement structure(final Type type, final Class<?> raw, final int depth) {
        if (Map.class.isAssignableFrom(raw)) {
            final JsonObject map = new JsonObject();
            map.add(keyOf(GsonTypes.argument(type, 0)),
                    sample(GsonTypes.argument(type, 1), "value", depth + 1));
            return map;
        }
        if (GsonTypes.isList(raw)) {
            final JsonArray list = new JsonArray();
            list.add(sample(GsonTypes.itemOf(type, raw), "value", depth + 1));
            return list;
        }
        return raw == Object.class || JsonElement.class.isAssignableFrom(raw) ? new JsonObject()
                : bean(type, raw, depth);
    }

    private JsonElement bean(final Type type, final Class<?> raw, final int depth) {
        open.add(raw);
        final JsonObject bean = new JsonObject();
        for (Class<?> owner = raw; owner != null && owner != Object.class; owner = owner.getSuperclass()) {
            Arrays.stream(owner.getDeclaredFields())
                    .forEach(field -> setIfRead(bean, type, fieldSample(type, field, depth)));
        }
        open.remove(raw);
        return bean;
    }

    // A field Gson reads, by its name, with a sample of its type as the bean's type gives it; null for one it skips
    private JsonObject fieldSample(final Type type, final Field field, final int depth) {
        if (!isRead(field)) {
            return null;
        }
        final String name = nameOf(field);
        final JsonObject one = new JsonObject();
        final Type fieldType = TypeToken.get(type).getRawType() == field.getDeclaringClass()
                ? GsonTypes.of(field, type) : field.getGenericType();
        one.add(name, sample(fieldType, name, depth + 1));
        return one;
    }

    private static boolean isRead(final Field field) {
        return !field.isSynthetic() && (field.getModifiers() & (Modifier.STATIC | Modifier.TRANSIENT)) == 0;
    }

    private static String nameOf(final Field field) {
        final SerializedName named = field.getAnnotation(SerializedName.class);
        return named == null ? field.getName() : named.value();
    }

    // Sets the bean's one field to its value if Gson reads it back so, else to null if that reads back, else leaves it
    // out: a field this Gson can't read, such as a java.time one without its adapter, costs the others nothing
    private void setIfRead(final JsonObject bean, final Type type, final JsonObject field) {
        if (field == null) {
            return;
        }
        final String name = field.keySet().iterator().next();
        if (readsBack(field, type)) {
            bean.add(name, field.get(name));
            return;
        }
        field.add(name, JsonNull.INSTANCE);
        if (readsBack(field, type)) {
            bean.add(name, JsonNull.INSTANCE);
        }
    }

    // A map's key: an enum's first constant, a number, or text
    private String keyOf(final Type key) {
        final Object example = Examples.of(TypeToken.get(key).getRawType(), "key");
        final JsonElement written = example == null ? null : written(example);
        return written == null || !written.isJsonPrimitive() ? "key" : written.getAsString();
    }

    // As Gson writes it, or as text if it can't, as with java.time on newer JDKs without an adapter
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the library's own exceptions vary by version
    private JsonElement written(final Object value) {
        try {
            return gson.toJsonTree(value);
        } catch (RuntimeException unwritable) {
            return new JsonPrimitive(String.valueOf(value));
        }
    }

    // Read only to see whether Gson can; the library throws its own unchecked exceptions, which differ by version.
    @SuppressWarnings({"CheckReturnValue", "PMD.AvoidCatchingGenericException"})
    private boolean readsBack(final JsonElement json, final Type type) {
        try {
            gson.fromJson(json, type);
            return true;
        } catch (RuntimeException unreadable) {
            return false;
        }
    }
}
