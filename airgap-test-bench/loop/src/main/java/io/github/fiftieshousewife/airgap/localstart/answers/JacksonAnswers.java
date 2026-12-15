package io.github.fiftieshousewife.airgap.localstart.answers;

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
        return new JacksonSamples(mapper).answer(type.toString());
    }
}
