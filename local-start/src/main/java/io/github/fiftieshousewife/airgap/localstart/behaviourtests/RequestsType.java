package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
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
        final ClassName explored = ClassName.get(javaPackage, ExploredType.NAME);
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("Sends a behaviour's request to the started application as the explorer sent it.\n")
                .addFields(constants())
                .addField(URI.class, "base", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(explored, "explored", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T(this)", explored).build())
                .addField(FieldSpec.builder(COOKIE_FILTER, "cookies", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T()", COOKIE_FILTER).build())
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC)
                        .addJavadoc("@param base the address the application answers at\n")
                        .addParameter(String.class, "base", Modifier.FINAL)
                        .addStatement("this.base = $T.create(base.endsWith($S) ? base : base + $S)", URI.class, "/",
                                "/").build())
                .addMethod(upTo(ClassName.get(javaPackage, NAME)))
                .addMethods(RequestsSending.methods(ended, ClassName.get(javaPackage, RequestsForm.NAME)))
                .addType(EndedType.of()).build();
    }

    private static List<FieldSpec> constants() {
        return Arrays.asList(constant(int.class, "MOST_REDIRECTS", CodeBlock.of("10")),
                constant(Pattern.class, "SESSION_ID", CodeBlock.of("$T.compile($S)", Pattern.class,
                        "(?i);jsessionid=[^/]*")),
                constant(String.class, "FORM", CodeBlock.of("$S", "application/x-www-form-urlencoded; charset=UTF-8")));
    }

    // A private constant of a generated class
    static FieldSpec constant(final Class<?> type, final String name, final CodeBlock value) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL).initializer(value)
                .build();
    }

    private static MethodSpec upTo(final ClassName self) {
        return MethodSpec.methodBuilder("upTo").addModifiers(Modifier.PUBLIC).returns(self)
                .addParameter(int.class, "at", Modifier.FINAL)
                .addJavadoc("@param at a behaviour's place in the order the explorer sent them\n"
                        + "@return this, once what the explorer sent before that behaviour is re-sent\n")
                .addStatement("explored.upTo(at)").addStatement("return this").build();
    }
}
