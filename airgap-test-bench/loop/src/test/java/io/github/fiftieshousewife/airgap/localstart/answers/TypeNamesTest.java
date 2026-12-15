package io.github.fiftieshousewife.airgap.localstart.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A type's name, as Java writes it, is read into its class, arguments and array dimensions, and the wrappers an HTTP
// client reads an answer through are taken off.
class TypeNamesTest {

    private static String answer(final String type) {
        return TypeNames.parse(type).answer().toString();
    }

    @Test
    void readsNestedArgumentsAndArrays() {
        final TypeNames map = TypeNames.parse("java.util.Map<java.lang.String, java.util.List<com.example.Rate[]>>");
        assertAll(
                () -> assertThat(map.name).isEqualTo("java.util.Map"),
                () -> assertThat(map.arguments).hasSize(2),
                () -> assertThat(map.arguments.get(1).arguments.get(0).arrays).isEqualTo(1),
                () -> assertThat(map)
                        .hasToString("java.util.Map<java.lang.String, java.util.List<com.example.Rate[]>>"),
                () -> assertThat(TypeNames.parse("java.util.List<? extends com.example.Rate>"))
                        .hasToString("java.util.List<com.example.Rate>"),
                () -> assertThat(TypeNames.parse("java.util.List<?>")).hasToString("java.util.List<java.lang.Object>"));
    }

    @Test
    void takesOffTheWrappersAClientReadsAnAnswerThrough() {
        assertAll(
                () -> assertThat(answer("org.springframework.http.ResponseEntity<com.example.Rate>"))
                        .isEqualTo("com.example.Rate"),
                () -> assertThat(answer("reactor.core.publisher.Mono<java.util.Optional<com.example.Rate>>"))
                        .isEqualTo("com.example.Rate"),
                () -> assertThat(answer("reactor.core.publisher.Flux<com.example.Rate>"))
                        .isEqualTo("java.util.List<com.example.Rate>"),
                () -> assertThat(answer("java.util.concurrent.CompletableFuture<java.lang.String>"))
                        .isEqualTo("java.lang.String"),
                () -> assertThat(answer("java.util.Optional<com.example.Rate>[]"))
                        .as("an array of wrappers is the array").isEqualTo("java.util.Optional<com.example.Rate>[]"));
    }
}
