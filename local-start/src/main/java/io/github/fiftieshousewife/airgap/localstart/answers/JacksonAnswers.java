package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

// Answers built the way Jackson 2 reads a type, with the application's own Jackson and every module it has.
final class JacksonAnswers implements TypeAnswers {

    private final ObjectMapper mapper;

    JacksonAnswers() {
        this(new ObjectMapper().findAndRegisterModules());
    }

    JacksonAnswers(final ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String[] answer(final TypeNames type) {
        final JavaType parsed;
        try {
            parsed = mapper.getTypeFactory().constructFromCanonical(type.toString());
        } catch (IllegalArgumentException unloadable) {
            return new String[0];
        }
        if (CharSequence.class.isAssignableFrom(parsed.getRawClass()) || parsed.getRawClass() == byte[].class) {
            return new String[] {"text/plain", "text"};
        }
        final JsonNode body = new JsonSamples(mapper).of(parsed);
        return body == null ? new String[0] : new String[] {"application/json", body.toString()};
    }
}
