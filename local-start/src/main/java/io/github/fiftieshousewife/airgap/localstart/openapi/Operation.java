package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.localstart.web.FormText;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

/**
 * One operation an API document describes, or a registered route's handler reads a body for: its method, its address
 * with the path's parameters in braces, escaped (see Urls#shown), as {@code /api/v1/clients/%7BclientId%7D}, the tag
 * it is listed under and its summary, the values it takes, in its path, query, headers and body, and whether a
 * document described it, and its body's type: the name of the schema of its body, which a document made from code
 * names after the class. {@link #sent} makes a request from values given each by name, a one-string body as text.
 */
@Builder(toBuilder = true)
@Getter
public final class Operation {

    private static final String FORM = "application/x-www-form-urlencoded";
    private static final List<String> MAY_HAVE_A_BODY = Arrays.asList("POST", "PUT");
    private final String method;
    private final URL url;
    private final String tag;
    private final String summary;
    @Getter(AccessLevel.NONE) private final List<Field> parameters;
    @Getter(AccessLevel.NONE) private final Object body;
    @Getter(AccessLevel.NONE) private final List<Field> properties;
    @Getter(AccessLevel.NONE) private final boolean form;
    private final boolean described;
    @Builder.Default private final String bodyType = "";

    /** @return the method and the address with its path's parameters, which no two operations share */
    public String key() {
        return method + " " + Urls.shown(url.getPath());
    }

    /** @return each value it takes, by its name, with the value the document gives, or empty */
    public Map<String, String> fields() {
        final Map<String, String> fields = new LinkedHashMap<>();
        all().forEach(field -> fields.putIfAbsent(field.getName(), field.getGiven()));
        return fields;
    }

    // Whether the named value is sent only in its own turn: a parameter or property the document doesn't require
    public boolean isOptional(final String name) {
        return all().noneMatch(field -> field.getName().equals(name) && field.isRequired());
    }

    // Whether the address holds the named value, so the operation can't be sent until it has one
    public boolean isInPath(final String name) {
        return parameters.stream().anyMatch(field -> field.getName().equals(name)
                && field.getPlace() == Field.Place.PATH);
    }

    // The same operation with a JSON object as its body (see OpenBody), for one the document gives no body, or only a
    // single value such as a string, which an application reading an object can't take
    public Operation withAnOpenJsonBody() {
        return body == null || body instanceof Field
                ? toBuilder().body(new OpenBody(fields().keySet())).form(false).build() : this;
    }

    // Whether a response's status shows the application reads a JSON object it wasn't sent: a 415 to no body, or a
    // 400 or 5xx to a single value
    public boolean opensAfter(final int status) {
        return body == null ? status == 415 : body instanceof Field && (status == 400 || status >= 500);
    }

    // The values the document allows a field, from its schema's enum or its operation's prose; none if it lists none
    public List<String> allowedOf(final String name) {
        return all().filter(field -> field.getName().equals(name)).flatMap(field -> field.getAllowed().stream())
                .distinct().collect(Collectors.toList());
    }

    // The limits the document gives a field's value, each by its schema's key, such as maximum or pattern
    public Map<String, String> limitsOf(final String name) {
        return all().filter(field -> field.getName().equals(name)).map(Field::getLimits).findFirst()
                .orElse(Collections.emptyMap());
    }

    // The type the document gives a field, such as integer; empty for one it doesn't describe
    public String typeOf(final String name) {
        return all().filter(field -> field.getName().equals(name)).map(Field::getType).findFirst().orElse("");
    }

    // In a JSON API, a POST or PUT given no body is sent an empty JSON object, as an empty form reads as no body
    Operation inAJsonApi() {
        return body == null && MAY_HAVE_A_BODY.contains(method) ? withAnOpenJsonBody() : this;
    }

    boolean takesJson() {
        return body != null && !form;
    }

    private Stream<Field> all() {
        return Stream.concat(parameters.stream(), properties.stream());
    }

    /**
     * @param values the value of each field sent, by its name; a field with none is left out
     * @return the request
     * @throws MalformedURLException if a value makes the address one no URL can hold
     */
    public Sent sent(final Map<String, String> values) throws MalformedURLException {
        String address = url.toString();
        for (final Field field : at(Field.Place.PATH, values)) {
            address = address.replace("%7B" + field.getName() + "%7D",
                    FormText.encoded(values.get(field.getName())).replace("+", "%20"));
        }
        final List<String> query = at(Field.Place.QUERY, values).stream()
                .map(field -> FormText.encoded(field.getName()) + "="
                        + FormText.encoded(values.get(field.getName())))
                .collect(Collectors.toList());
        final Map<String, String> headers = new LinkedHashMap<>();
        at(Field.Place.HEADER, values).forEach(field -> headers.put(field.getName(), values.get(field.getName())));
        return Sent.builder().method(method).url(Urls.of(address + (query.isEmpty() ? "" : "?"
                + String.join("&", query)))).headers(headers).body(bodyOf(values)).contentType(contentType()).build();
    }

    // Its parameters in the place given that have a value
    private List<Field> at(final Field.Place place, final Map<String, String> values) {
        return parameters.stream().filter(field -> field.getPlace() == place && values.containsKey(field.getName()))
                .collect(Collectors.toList());
    }

    // With no body, an empty form for a method that may have one, as a browser and an HTTP client such as RestAssured
    // send it, so a test sends the same request the explorer did
    private String contentType() {
        if (body == null) {
            return MAY_HAVE_A_BODY.contains(method) ? FORM : "";
        }
        return form ? FORM : "application/json";
    }

    private String bodyOf(final Map<String, String> values) {
        if (body == null || form) {
            return body == null ? "" : Shapes.form(properties, values);
        }
        return Field.bodyText(Shapes.filled(body, values), body);
    }
}
