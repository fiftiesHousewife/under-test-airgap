package io.github.fiftieshousewife.airgap.localstart.answers;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

// Answers built the way Jackson 3 reads a type, with the application's own Jackson and every module it has. Jackson 3
// runs only on Java 17 and later, so this class is loaded only there, though it is compiled for Java 8.
final class Jackson3Answers implements TypeAnswers {

    private final ObjectMapper mapper;

    Jackson3Answers() {
        this(JsonMapper.builder().findAndAddModules().build());
    }

    Jackson3Answers(final ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String[] answer(final TypeNames type) {
        return new Jackson3Samples(mapper).answer(type.toString());
    }
}
