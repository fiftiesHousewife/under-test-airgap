package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;

// The generated class Setup: the requests a test class sends before its tests, the sign-in (see Setups), read from the
// fixture beside the tests by their place in the order the explorer sent them. Each is sent as the explorer sent it,
// and must be taken. The fixture also holds each table's state at the explorer's start; the first class's setup checks
// the tables against them, before any test, for StartingDataTest.
final class SetupType {

    static final String NAME = "Setup";
    static final String FIXTURE = "setup.json";
    private static final ClassName JSON_PATH = ClassName.get("io.restassured.path.json", "JsonPath");
    private static final TypeName REQUEST = ParameterizedTypeName.get(Map.class, String.class, Object.class);

    private SetupType() {
    }

    // forTesting: <Application>ForTesting, which starts the application once for the run and resets its databases
    static TypeSpec of(final ClassName requests, final ClassName forTesting) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("The requests a test class sends before its tests, and its databases put back after.\n")
                .addField(RequestsType.constant(String.class, "FIXTURE", CodeBlock.of("$S", FIXTURE)))
                .addField(fromFixture(ParameterizedTypeName.get(ClassName.get(List.class), REQUEST), "REQUESTS",
                        requests))
                .addField(fromFixture(ParameterizedTypeName.get(List.class, String.class), "START", requests))
                .addField(FieldSpec.builder(Object.class, "CHECKING", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("new Object()").build())
                .addField(ParameterizedTypeName.get(Map.class, String.class, String.class), "differences",
                        Modifier.PRIVATE, Modifier.STATIC)
                .addField(requests, "sending", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE)
                        .addParameter(requests, "sending", Modifier.FINAL)
                        .addStatement("this.sending = sending").build())
                .addMethod(setUp(requests, forTesting)).addMethod(startedAs()).addMethod(tearDown(forTesting))
                .addMethod(send()).addMethod(requestAt()).build();
    }

    // A list the fixture holds, named in lower case, read once
    private static FieldSpec fromFixture(final TypeName type, final String name, final ClassName requests) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL).initializer(
                "$T.from($T.requireNonNull($W$T.class.getResource(FIXTURE),$WFIXTURE))$W.getList($S)", JSON_PATH,
                Objects.class, requests, name.toLowerCase(Locale.ROOT)).build();
    }

    private static MethodSpec setUp(final ClassName requests, final ClassName forTesting) {
        return MethodSpec.methodBuilder("setUp").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(requests)
                .varargs().addParameter(int[].class, "places", Modifier.FINAL)
                .addJavadoc("Starts the application once a run, and sends a test class's setup, which must be"
                        + " taken.\n\n"
                        + "@param places the sign-in's place in the order the explorer sent its requests, if the"
                        + " tests need it\n"
                        + "@return what the class's tests send with, its cookies those the setup got\n")
                .addCode(checkedFirst(forTesting))
                .addStatement("final $T requests = new $T($T.running().address())", requests, requests, forTesting)
                .addStatement("final $T setup = new $T(requests)", ClassName.get(requests.packageName(), NAME),
                        ClassName.get(requests.packageName(), NAME))
                .beginControlFlow("for (final int at : places)").addStatement("setup.send(at)")
                .endControlFlow().addStatement("return requests").build();
    }

    // The first class's setup checks each table against its state at the explorer's start
    private static CodeBlock checkedFirst(final ClassName forTesting) {
        return CodeBlock.builder().beginControlFlow("synchronized (CHECKING)")
                .beginControlFlow("if (differences == null)")
                .addStatement("differences = new $T<>()", HashMap.class)
                .addStatement("final String[] started = START.toArray(new String[0])")
                .beginControlFlow("for (final String each : $T.running().differing(started))", forTesting)
                .addStatement("final int named = each.indexOf($S)", ": ")
                .addStatement("differences.put(each.substring(0, named), each.substring(named + 2))")
                .endControlFlow().endControlFlow().endControlFlow().build();
    }

    private static MethodSpec startedAs() {
        return MethodSpec.methodBuilder("startedAs").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "table", Modifier.FINAL)
                .addJavadoc("How the rows of a table, named {@code <database>/<table>}, differed from the explorer's"
                        + " start when\nthe first class set up.\n\n"
                        + "@return how they differed; nothing if they didn't, or no class has set up\n")
                .beginControlFlow("synchronized (CHECKING)")
                .addStatement("return differences == null ? $S : differences.getOrDefault(table, $S)", "", "")
                .endControlFlow().build();
    }

    private static MethodSpec tearDown(final ClassName forTesting) {
        return MethodSpec.methodBuilder("tearDown").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addJavadoc("Puts the databases back to the reference data, if a statement may have changed them.\n")
                .addStatement("$T.running().reset()", forTesting).build();
    }

    // The fixture: each request a test sends first, with its place in the run, method, address, content_type, body and
    // headers; and each table's state at the explorer's start
    static String fixtureOf(final Setups setups, final List<String> start) {
        final List<String> lines = new ArrayList<>();
        for (final int at : setups.places()) {
            final Map<?, ?> each = setups.at(at);
            final Map<String, Object> request = new LinkedHashMap<>();
            request.put("at", at);
            request.put("method", RecordedRequest.methodOf(each));
            request.putAll(RecordedRequest.of(each));
            lines.add(JsonWriting.of(request));
        }
        return "{\"requests\": [\n" + String.join(",\n", lines) + "\n],\n\"start\": " + JsonWriting.of(start) + "}\n";
    }

    private static MethodSpec send() {
        return MethodSpec.methodBuilder("send").addParameter(int.class, "at", Modifier.FINAL)
                .addStatement("final $T request = requestAt(at)", REQUEST)
                .addStatement("(($T<?, ?>) request.getOrDefault($S, $T.emptyMap())).forEach((name, value) ->$W"
                        + "sending.header(String.valueOf(name), String.valueOf(value)))", Map.class, "headers",
                        Collections.class)
                .addStatement("sending.send(request.get($S) + $S + request.get($S),$W"
                        + "String.valueOf(request.getOrDefault($S, $S)),$W"
                        + "String.valueOf(request.getOrDefault($S, $S))).taken()",
                        "method", " ", "address", "content_type", "", "body", "").build();
    }

    private static MethodSpec requestAt() {
        return MethodSpec.methodBuilder("requestAt").addModifiers(Modifier.PRIVATE, Modifier.STATIC).returns(REQUEST)
                .addParameter(int.class, "at", Modifier.FINAL)
                .addStatement("return REQUESTS.stream().filter(request -> (($T) request.get($S)).intValue() == at)"
                        + "$W.findFirst()$W.orElseThrow(() -> new $T($S + at + $S + FIXTURE))", Number.class, "at",
                        IllegalStateException.class, "airgap: no request ", " in ").build();
    }
}
