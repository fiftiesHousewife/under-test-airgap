package io.github.fiftieshousewife.airgap.agent.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;

// Each client's request is read from its own objects, in every shape its versions have: the method, the URL, the type
// the answer is read into (a Flux, or a list, as a list of it), and the JSON library that reads it, where the client
// says; nothing where any of the first three can't be found.
class ClientRequestsTest {

    private static final String URL = ClientShapes.URL.toString();
    private static final Type RATES = new ParameterizedTypeReference<List<ClientShapes.Request>>() { }.getType();
    private static final String RATES_NAME = "java.util.List<" + ClientShapes.Request.class.getName() + ">";

    @Test
    void readsRestClientsRequestInEachSpringVersionsShape() {
        final ClientShapes.Client gson = new ClientShapes.Client(Arrays.asList(new Object(),
                new ClientShapes.GsonHttpMessageConverter(), new ClientShapes.MappingJackson2HttpMessageConverter()));
        final ClientShapes.Client plain = new ClientShapes.Client(Collections.emptyList());
        assertAll(
                () -> assertThat(ClientRequests.restClient(gson.new SpringSixTwoSpec(), String.class))
                        .containsExactly("POST", URL, "java.lang.String", "gson"),
                () -> assertThat(ClientRequests.restClient(plain.new SpringSixOneSpec(),
                        new ParameterizedTypeReference<List<ClientShapes.Request>>() { }))
                        .containsExactly("GET", URL, RATES_NAME, ""),
                () -> assertThat(ClientRequests.restClient(new Object(), String.class)).isEmpty(),
                () -> assertThat(ClientRequests.restClient(plain.new SpringSixTwoSpec(), "not a type")).isEmpty());
    }

    @Test
    void readsWebClientsRequestInEachSpringVersionsShape() {
        assertAll(
                () -> assertThat(ClientRequests.webClient(new ClientShapes.WebClientSpec(), RATES, "bodyToMono"))
                        .containsExactly("GET", URL, RATES_NAME, ""),
                () -> assertThat(ClientRequests.webClient(new ClientShapes.OldWebClientSpec(), String.class,
                        "bodyToFlux")).containsExactly("GET", URL, "java.util.List<java.lang.String>", ""),
                () -> assertThat(ClientRequests.webClient(new ClientShapes.WebClientSpec(), null, "toEntityList"))
                        .isEmpty());
    }

    @Test
    void readsFeignsRequestFromTheResponseAndItsLibraryFromTheDecoder() {
        assertAll(
                () -> assertThat(ClientRequests.feign(new ClientShapes.GsonDecoder(), new ClientShapes.FeignResponse(),
                        RATES)).containsExactly("GET", URL, RATES_NAME, "gson"),
                () -> assertThat(ClientRequests.feign(new ClientShapes.SpringDecoder(),
                        new ClientShapes.FeignResponse(), String.class)).containsExactly("GET", URL,
                        "java.lang.String", ""),
                () -> assertThat(ClientRequests.feign(new ClientShapes.GsonDecoder(), null, RATES)).isEmpty());
    }

    @Test
    void namesTheLibraryOfTheFirstReaderThatNamesOne() {
        assertAll(
                () -> assertThat(Reflected.parser(Arrays.asList(null,
                        new ClientShapes.MappingJackson2HttpMessageConverter(),
                        new ClientShapes.GsonHttpMessageConverter()))).isEqualTo("jackson"),
                () -> assertThat(Reflected.parser(Collections.singletonList(
                        new ClientShapes.JacksonJsonHttpMessageConverter()))).isEqualTo("jackson3"),
                () -> assertThat(Reflected.parser(Collections.singletonList(new ClientShapes.Jackson3Decoder())))
                        .isEqualTo("jackson3"),
                () -> assertThat(Reflected.parser(Collections.singletonList(new Object()))).isEmpty());
    }
}
