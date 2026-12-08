package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;

// The generated class Explored: the requests the explorer sent that may have changed the data, in order, read from the
// fixture beside the tests; each before a test's own is sent again, unchecked, so the test meets the data the explorer
// met, in any class order. A class's tests reset the databases first, so each starts from the started application.
// Requests that change nothing, such as a GET, aren't sent again: a test's own requests set up its session.
final class ExploredType {

    static final String NAME = "Explored";
    static final String FIXTURE = "explored.json";
    private static final ClassName JSON_PATH = ClassName.get("io.restassured.path.json", "JsonPath");
    private static final TypeName REQUEST = ParameterizedTypeName.get(Map.class, String.class, Object.class);
    private static final List<String> READS = Arrays.asList("GET", "HEAD", "OPTIONS");
    private static final List<Integer> REFUSED_BEFORE_WORK = Arrays.asList(400, 401, 404, 405, 406, 415);

    private ExploredType() {
    }

    static TypeSpec of(final ClassName requests) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addField(RequestsType.constant(String.class, "FIXTURE", CodeBlock.of("$S", FIXTURE)))
                .addField(ParameterizedTypeName.get(ClassName.get(List.class), REQUEST), "explored",
                        Modifier.PRIVATE, Modifier.FINAL)
                .addField(requests, "requests", Modifier.PRIVATE, Modifier.FINAL)
                .addField(int.class, "sent", Modifier.PRIVATE)
                .addMethod(MethodSpec.constructorBuilder().addParameter(requests, "requests", Modifier.FINAL)
                        .addStatement("this.requests = requests")
                        .addStatement("this.explored = $T.from($T.requireNonNull($T.class.getResource("
                                + "FIXTURE),$WFIXTURE)).getList($S)", JSON_PATH, Objects.class, requests, "requests")
                        .build())
                .addMethod(upTo()).addMethod(send()).addMethod(atOf()).build();
    }

    // The requests the explorer sent that may have changed the data, each with its place in the run, method, address,
    // content_type, body and headers, for the fixture: re-sending the others would only slow the tests down
    static String fixtureOf(final List<?> behaviours) {
        final List<String> lines = new ArrayList<>();
        for (int at = 0; at < behaviours.size(); at++) {
            final Map<?, ?> each = (Map<?, ?>) behaviours.get(at);
            if (mayChangeData(each)) {
                final Map<String, Object> request = new LinkedHashMap<>();
                request.put("at", at);
                request.put("method", RecordedRequest.methodOf(each));
                request.putAll(RecordedRequest.of(each));
                lines.add(JsonWriting.of(request));
            }
        }
        return "{\"requests\": [\n" + String.join(",\n", lines) + "\n]}\n";
    }

    // A request other than a read, such as a login or a create, unless the application refused it before it did
    // anything: one refused later, such as a 403 for a business rule or a 500, may have used up an id
    private static boolean mayChangeData(final Map<?, ?> behaviour) {
        return !READS.contains(RecordedRequest.methodOf(behaviour))
                && !REFUSED_BEFORE_WORK.contains(Values.number(behaviour, "status", 0));
    }

    private static MethodSpec upTo() {
        return MethodSpec.methodBuilder("upTo").addParameter(int.class, "at", Modifier.FINAL)
                .addComment("Each kept request before the one at, unchecked; the test sends that one itself")
                .beginControlFlow("for (; sent < explored.size() && atOf(sent) <= at; sent++)")
                .beginControlFlow("if (atOf(sent) < at)")
                .addStatement("send(explored.get(sent))")
                .endControlFlow().endControlFlow().build();
    }

    private static MethodSpec send() {
        return MethodSpec.methodBuilder("send").addModifiers(Modifier.PRIVATE)
                .addParameter(REQUEST, "request", Modifier.FINAL)
                .addStatement("(($T<?, ?>) request.getOrDefault($S, $T.emptyMap())).forEach((name, value) ->$W"
                        + "requests.header(String.valueOf(name), String.valueOf(value)))", Map.class, "headers",
                        Collections.class)
                .addStatement("requests.send(request.get($S) + $S + request.get($S),$W"
                        + "String.valueOf(request.getOrDefault($S, $S)),$W"
                        + "String.valueOf(request.getOrDefault($S, $S)))",
                        "method", " ", "address", "content_type", "", "body", "").build();
    }

    private static MethodSpec atOf() {
        return MethodSpec.methodBuilder("atOf").addModifiers(Modifier.PRIVATE).returns(int.class)
                .addParameter(int.class, "index", Modifier.FINAL)
                .addStatement("return (($T) explored.get(index).get($S)).intValue()", Number.class, "at").build();
    }
}
