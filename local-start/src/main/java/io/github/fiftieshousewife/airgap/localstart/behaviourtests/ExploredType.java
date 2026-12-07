package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;

// The generated class Explored: the explorer's behaviours in the order it sent them, read from the fixture beside the
// tests, re-sent unchecked up to the one a test sends, so each test meets the state the explorer met in any class
// order. A class's tests reset the databases first, so each starts from the started application.
final class ExploredType {

    static final String NAME = "Explored";
    static final String FIXTURE = "explored.json";
    private static final ClassName JSON_PATH = ClassName.get("io.restassured.path.json", "JsonPath");
    private static final TypeName BEHAVIOUR = ParameterizedTypeName.get(Map.class, String.class, Object.class);

    private ExploredType() {
    }

    static TypeSpec of(final ClassName requests) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addField(RequestsType.constant(String.class, "FIXTURE", CodeBlock.of("$S", FIXTURE)))
                .addField(ParameterizedTypeName.get(ClassName.get(List.class), BEHAVIOUR), "behaviours",
                        Modifier.PRIVATE, Modifier.FINAL)
                .addField(requests, "requests", Modifier.PRIVATE, Modifier.FINAL)
                .addField(int.class, "sent", Modifier.PRIVATE)
                .addMethod(MethodSpec.constructorBuilder().addParameter(requests, "requests", Modifier.FINAL)
                        .addStatement("this.requests = requests")
                        .addStatement("this.behaviours = $T.from($T.requireNonNull($T.class.getResourceAsStream("
                                + "FIXTURE),$WFIXTURE)).getList($S)", JSON_PATH, Objects.class, requests, "behaviours")
                        .build())
                .addMethods(Arrays.asList(upTo(), valuesOf(requests.peerClass(RequestsForm.NAME)))).build();
    }

    private static MethodSpec upTo() {
        return MethodSpec.methodBuilder("upTo").addParameter(int.class, "at", Modifier.FINAL)
                .addComment("Each behaviour sent before the one at and not yet sent, unchecked; then that one counted")
                .beginControlFlow("for (; sent < at; sent++)")
                .addStatement("final $T behaviour = behaviours.get(sent)", BEHAVIOUR)
                .addStatement("requests.send($T.valueOf(behaviour.get($S)),$W$T.valueOf(behaviour.get($S)),"
                        + " valuesOf(behaviour))", String.class, "method", String.class, "address")
                .endControlFlow().addStatement("sent = at + 1").build();
    }

    private static MethodSpec valuesOf(final ClassName form) {
        return MethodSpec.methodBuilder("valuesOf").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(RequestsType.NAMED_VALUES).addParameter(BEHAVIOUR, "behaviour", Modifier.FINAL)
                .addStatement("final $T values = new $T<>()", RequestsType.NAMED_VALUES, LinkedHashMap.class)
                .addStatement("(($T<?, ?>) behaviour.get($S)).forEach((name, value) ->$Wvalues.put($T.valueOf(name),"
                        + " $T.valueOf($T.valueOf(value))))", Map.class, "values", String.class, form, String.class)
                .addStatement("(($T<?>) behaviour.get($S)).forEach(name ->$Wvalues.put($T.valueOf(name),"
                        + " $T.given($T.valueOf(name))))", List.class, "given", String.class, form, String.class)
                .addStatement("return values").build();
    }
}
