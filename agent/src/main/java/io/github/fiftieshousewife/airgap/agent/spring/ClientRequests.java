package io.github.fiftieshousewife.airgap.agent.spring;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// What each HTTP client is about to read an answer for, from its own objects: {method, URL, type, parser}, or nothing
// if any of the first three can't be found. The fields named are those of each library's versions the agent's tests
// prove: Spring's RestTemplate 5 and later, RestClient 6.1 and later, WebClient 5.3 and later, Feign 10 and later.
final class ClientRequests {

    private static final List<String> TAKEN_AS_LISTS = Arrays.asList("bodyToFlux", "toEntityList", "toEntityFlux");

    private ClientRequests() {
    }

    // RestClient's response spec: the request it holds (6.1), or the spec it came from (6.2 and later)
    static String[] restClient(final Object spec, final Object type) {
        final Object client = Reflected.field(spec, "this$0");
        final Object converters = Reflected.field(client, "messageConverters");
        return of(requestOf(spec), Reflected.typeName(type),
                converters instanceof Iterable ? Reflected.parser((Iterable<?>) converters) : "");
    }

    // WebClient's response spec; a Flux, or a list, reads a JSON list of the type. Its JSON is Jackson's.
    static String[] webClient(final Object spec, final Object type, final String method) {
        final String name = Reflected.typeName(type);
        final boolean list = TAKEN_AS_LISTS.contains(method) && name != null;
        return of(requestOf(spec), list ? "java.util.List<" + name + ">" : name, "");
    }

    // A Feign decoder, given the response, which holds its request
    static String[] feign(final Object decoder, final Object response, final Object type) {
        final Object request = Reflected.call(response, "request");
        return of(new Object[] {Reflected.call(request, "httpMethod"), Reflected.call(request, "url")},
                Reflected.typeName(type), Reflected.parser(Collections.singletonList(decoder)));
    }

    // {method, URL}: the spec's own fields, else those of the request or spec it holds, else its request supplier's
    static Object[] requestOf(final Object spec) {
        final Object method = Reflected.field(spec, "httpMethod");
        final Object url = Reflected.field(spec, "uri");
        if (method != null && url != null) {
            return new Object[] {method, url};
        }
        final Object[] held = heldRequest(spec);
        if (held.length > 0) {
            return held;
        }
        final Object from = Reflected.field(spec, "requestHeadersSpec");
        return from == null ? new Object[2] : requestOf(from);
    }

    // {method, URL} of the request the spec holds, or its supplier gives; nothing if neither
    private static Object[] heldRequest(final Object spec) {
        final Object request = Reflected.field(spec, "clientRequest");
        final Object held = request != null ? request : Reflected.call(Reflected.field(spec, "requestSupplier"),
                "get");
        return held == null ? new Object[0]
                : new Object[] {Reflected.call(held, "getMethod"), Reflected.call(held, "getURI")};
    }

    private static String[] of(final Object[] methodAndUrl, final String type, final String parser) {
        if (methodAndUrl[0] == null || methodAndUrl[1] == null || type == null) {
            return new String[0];
        }
        return new String[] {String.valueOf(methodAndUrl[0]), String.valueOf(methodAndUrl[1]), type, parser};
    }
}
