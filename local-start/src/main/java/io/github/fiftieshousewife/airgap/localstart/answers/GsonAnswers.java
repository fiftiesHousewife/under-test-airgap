package io.github.fiftieshousewife.airgap.localstart.answers;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;

// Answers built the way Gson reads a type: by its fields, as the application's own Gson, with its defaults.
final class GsonAnswers implements TypeAnswers {

    private final Gson gson;

    GsonAnswers() {
        this(new Gson());
    }

    GsonAnswers(final Gson gson) {
        this.gson = gson;
    }

    @Override
    public String[] answer(final TypeNames type) {
        final Type parsed;
        try {
            parsed = typeOf(type);
        } catch (ClassNotFoundException | LinkageError | IllegalArgumentException unloadable) {
            return new String[0];
        }
        if (CharSequence.class.isAssignableFrom(TypeToken.get(parsed).getRawType())) {
            return new String[] {"text/plain", "text"};
        }
        final JsonElement body = new GsonSamples(gson).of(parsed);
        return body == null ? new String[0] : new String[] {"application/json", gson.toJson(body)};
    }

    // The type, loaded from the application's classes, its arguments too
    static Type typeOf(final TypeNames type) throws ClassNotFoundException {
        Type parsed = Class.forName(type.name, false, GsonAnswers.class.getClassLoader());
        if (!type.arguments.isEmpty()) {
            final Type[] arguments = new Type[type.arguments.size()];
            for (int i = 0; i < arguments.length; i++) {
                arguments[i] = typeOf(type.arguments.get(i));
            }
            parsed = TypeToken.getParameterized(parsed, arguments).getType();
        }
        for (int i = 0; i < type.arrays; i++) {
            parsed = TypeToken.getArray(parsed).getType();
        }
        return parsed;
    }
}
