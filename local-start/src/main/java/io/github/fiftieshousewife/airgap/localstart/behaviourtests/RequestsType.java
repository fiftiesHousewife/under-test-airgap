package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.net.URI;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.lang.model.element.Modifier;

// The generated class Requests, which sends a behaviour's request to the started application as the explorer sent it:
// its fields, its constructor and the values a test hands it. Sending is RequestsSending's; the result, Ended's.
final class RequestsType {

    static final String NAME = "Requests";
    static final ClassName COOKIE_FILTER = ClassName.get("io.restassured.filter.cookie", "CookieFilter");
    static final TypeName NAMED_VALUES = ParameterizedTypeName.get(Map.class, String.class, String.class);

    private RequestsType() {
    }

    static TypeSpec of(final String javaPackage) {
        final ClassName ended = ClassName.get(javaPackage, NAME, EndedType.NAME);
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addJavadoc("Written by airgap's local start. Sends a behaviour's request to the started application as"
                        + " the explorer sent it:\nits values in the query, or as a form for a POST, the class's"
                        + " cookies kept, and each redirect followed.\n")
                .addField(constant(int.class, "MOST_REDIRECTS", "10"))
                .addField(constant(String.class, "FORM", "\"application/x-www-form-urlencoded; charset=UTF-8\""))
                .addField(URI.class, "base", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(COOKIE_FILTER, "cookies", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T()", COOKIE_FILTER).build())
                .addMethod(MethodSpec.constructorBuilder().addParameter(String.class, "base", Modifier.FINAL)
                        .addStatement("this.base = $T.create(base.endsWith($S) ? base : base + $S)", URI.class, "/",
                                "/").build())
                .addMethod(values()).addMethod(given()).addMethod(date())
                .addMethods(RequestsSending.methods(ended))
                .addType(EndedType.of()).build();
    }

    private static FieldSpec constant(final Class<?> type, final String name, final String value) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL).initializer(value)
                .build();
    }

    private static MethodSpec values() {
        return MethodSpec.methodBuilder("values").addModifiers(Modifier.STATIC).returns(NAMED_VALUES)
                .addParameter(String[].class, "namesAndValues", Modifier.FINAL).varargs()
                .addStatement("final $T values = new $T<>()", NAMED_VALUES, LinkedHashMap.class)
                .beginControlFlow("for (int at = 0; at + 1 < namesAndValues.length; at += 2)")
                .addStatement("values.put(namesAndValues[at], namesAndValues[at + 1])")
                .endControlFlow().addStatement("return values").build();
    }

    private static MethodSpec given() {
        return MethodSpec.methodBuilder("given").addModifiers(Modifier.STATIC).returns(String.class)
                .addJavadoc("A value the explore settings give, such as a login's password: read from"
                        + " airgap.value.<field>, never written.\n")
                .addParameter(String.class, "field", Modifier.FINAL)
                .addStatement("return $T.getProperty($S + field, $S)", System.class, "airgap.value.", "").build();
    }

    private static MethodSpec date() {
        return MethodSpec.methodBuilder("date").addModifiers(Modifier.STATIC).returns(String.class)
                .addJavadoc("A date kept relative to the day the explorer sent it, made on the day the test runs.\n")
                .addParameter(int.class, "days", Modifier.FINAL)
                .addStatement("return $T.now().plusDays(days).toString()", LocalDate.class).build();
    }
}
