package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * An operation for a route the application registered whose handler reads a JSON body, or whose path holds a variable
 * the explorer fills, where no API document describes it: each variable in the path, its fields in the query, and its
 * body's properties in a JSON object, each sent as text, since the agent records only their names.
 */
public final class RegisteredOperations {

    private RegisteredOperations() {
    }

    /**
     * @param route a route whose handler reads a JSON body, or whose path holds a variable
     * @return the operation that sends it
     */
    public static Operation withAJsonBody(final RegisteredRoute route) {
        final List<Field> properties = route.getBodyFields().stream().map(name -> field(name, Field.Place.BODY))
                .collect(Collectors.toList());
        final Map<String, Field> body = new LinkedHashMap<>();
        properties.forEach(property -> body.put(property.getName(), property));
        return Operation.builder().method(route.getMethod()).url(route.getUrl()).tag("").summary("")
                .parameters(Stream.concat(Urls.unfilled(route.getUrl().getPath()).stream()
                        .map(name -> field(name, Field.Place.PATH).toBuilder().required(true).build()),
                        route.getFields().keySet().stream().map(name -> field(name, Field.Place.QUERY)))
                        .collect(Collectors.toList()))
                .body(Collections.unmodifiableMap(body)).properties(properties).form(false).build();
    }

    private static Field field(final String name, final Field.Place place) {
        return Field.builder().name(name).place(place).type("").required(false).given("").build();
    }
}
