package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

// Reads one operation of a document: its parameters, the path's and its own, in its path, query and headers, and its
// body: OpenAPI 3's requestBody, as JSON or a form, or Swagger 2's body parameter, or its formData parameters as a
// form. A cookie's parameter is left out.
final class Operations {

    private static final Map<String, Field.Place> PLACES = new HashMap<>();
    private static final Set<String> SET_BY_THE_CLIENT = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    static {
        SET_BY_THE_CLIENT.addAll(Arrays.asList("accept", "content-type", "authorization", "content-length",
                "transfer-encoding", "host", "connection"));
        PLACES.put("path", Field.Place.PATH);
        PLACES.put("query", Field.Place.QUERY);
        PLACES.put("header", Field.Place.HEADER);
        PLACES.put("formData", Field.Place.BODY);
    }

    private final Map<?, ?> document;

    Operations(final Map<?, ?> document) {
        this.document = document;
    }

    // The operation of this method, lower-case as the document writes it, on a path's item
    Operation of(final String method, final URL url, final Object path) {
        final Map<?, ?> operation = Nodes.map(path, method);
        final List<Map<?, ?>> declared = new ArrayList<>();
        Nodes.list(path, "parameters").forEach(each -> declared.add(resolved(each)));
        Nodes.list(operation, "parameters").forEach(each -> declared.add(resolved(each)));
        final BodyShapes shapes = new BodyShapes(document);
        final String prose = ProseValues.proseOf(operation);
        final List<Field> formData = in(declared, "formData", prose);
        final Optional<String> sentAs = sentAs(Nodes.map(operation, "requestBody"));
        final Object body = formData.isEmpty() ? bodyOf(declared, operation, shapes) : Collections.emptyMap();
        return Operation.builder().method(ApiDocument.method(method)).url(url).tag(Nodes.list(operation, "tags")
                .stream().findFirst().map(String::valueOf).orElse("")).summary(Nodes.text(operation, "summary"))
                .description(Nodes.text(operation, "description"))
                .parameters(parameters(declared, url, prose)).body(body)
                .properties(formData.isEmpty() ? shapes.found() : formData)
                .form(!formData.isEmpty() || sentAs.map(type -> type.contains("x-www-form-urlencoded")).orElse(false))
                .described(true).bodyType(BodyTypes.of(declared, operation)).build();
    }

    // Whether the operation takes only an upload: a multipart body, or a file among its form's fields
    boolean isAnUpload(final String method, final Object path) {
        final Map<?, ?> operation = Nodes.map(path, method);
        final boolean multipartOnly = !Nodes.map(resolved(Nodes.map(operation, "requestBody")), "content").isEmpty()
                && !sentAs(Nodes.map(operation, "requestBody")).isPresent();
        return multipartOnly || Nodes.list(operation, "parameters").stream()
                .anyMatch(each -> "file".equals(Nodes.type(resolved(each))));
    }

    // Each path, query and header parameter declared; and each part of the path in braces that no path parameter
    // declares, as a document may leave one out, so it is given a value of its own all the same
    private static List<Field> parameters(final List<Map<?, ?>> declared, final URL url, final String prose) {
        final List<Field> fields = declared.stream().filter(Operations::isParameter).map(each -> field(each, prose))
                .collect(Collectors.toCollection(ArrayList::new));
        Urls.unfilled(url.getPath()).stream().filter(name -> fields.stream().noneMatch(field -> field.getName()
                .equals(name) && field.getPlace() == Field.Place.PATH)).forEach(name -> fields.add(Field.builder()
                .name(name).place(Field.Place.PATH).type("").required(true).given("").build()));
        return fields;
    }

    // A path, query or header parameter; not a header OpenAPI says to ignore, nor one the HTTP client sets itself
    private static boolean isParameter(final Map<?, ?> parameter) {
        final String in = Nodes.text(parameter, "in");
        return PLACES.containsKey(in) && !"formData".equals(in) && !("header".equals(in)
                && SET_BY_THE_CLIENT.contains(Nodes.text(parameter, "name")));
    }

    private static List<Field> in(final List<Map<?, ?>> declared, final String place, final String prose) {
        return declared.stream().filter(parameter -> place.equals(Nodes.text(parameter, "in")))
                .map(each -> field(each, prose)).collect(Collectors.toList());
    }

    private static Field field(final Map<?, ?> parameter, final String prose) {
        final Field.Place place = PLACES.get(Nodes.text(parameter, "in"));
        final Map<?, ?> schema = Nodes.map(parameter, "schema");
        final String name = Nodes.text(parameter, "name");
        return Field.builder().name(name).place(place)
                .type(Nodes.typeOf(schema.isEmpty() ? parameter : schema))
                .required(isRequired(parameter, place)).given(given(parameter, schema, ProseValues.of(prose, name)))
                .allowed(allowed(schema.isEmpty() ? parameter : schema, prose, name)).build();
    }

    // The values the schema's enum allows, then those the prose gives
    private static List<String> allowed(final Map<?, ?> schema, final String prose, final String name) {
        final Set<String> values = new LinkedHashSet<>(Nodes.allowed(schema));
        values.addAll(ProseValues.all(prose, name));
        return new ArrayList<>(values);
    }

    // The value the parameter's own example gives, else its schema's, else its operation's prose
    private static String given(final Map<?, ?> parameter, final Map<?, ?> schema, final String inProse) {
        final String own = Nodes.given(parameter);
        if (!own.isEmpty()) {
            return own;
        }
        final String schemas = Nodes.given(schema);
        return schemas.isEmpty() ? inProse : schemas;
    }

    // A path's value always is; a query's, a header's or a form's if the document says so
    private static boolean isRequired(final Map<?, ?> parameter, final Field.Place place) {
        return place == Field.Place.PATH || "true".equals(Nodes.text(parameter, "required"));
    }

    // Swagger 2's body parameter's shape, else the JSON or form content of OpenAPI 3's requestBody; null if neither
    private Object bodyOf(final List<Map<?, ?>> declared, final Map<?, ?> operation, final BodyShapes shapes) {
        final Optional<Map<?, ?>> parameter = declared.stream().filter(each -> "body".equals(Nodes.text(each, "in")))
                .findFirst();
        if (parameter.isPresent()) {
            return shapes.shapeOf(Nodes.map(parameter.get(), "schema"));
        }
        final Map<?, ?> content = Nodes.map(resolved(Nodes.map(operation, "requestBody")), "content");
        return sentAs(Nodes.map(operation, "requestBody"))
                .map(type -> shapes.shapeOf(Nodes.map(Nodes.map(content, type), "schema"))).orElse(null);
    }

    // The first content type of the requestBody the explorer sends: JSON, any, or a form
    private Optional<String> sentAs(final Map<?, ?> requestBody) {
        return Nodes.map(resolved(requestBody), "content").keySet().stream().map(String::valueOf)
                .filter(type -> type.contains("json") || "*/*".equals(type) || type.contains("x-www-form-urlencoded"))
                .findFirst();
    }

    private Map<?, ?> resolved(final Object part) {
        final Map<?, ?> map = part instanceof Map ? (Map<?, ?>) part : Collections.emptyMap();
        final String ref = Nodes.text(map, "$ref");
        return ref.isEmpty() ? map : new BodyShapes(document).resolved(ref);
    }
}
