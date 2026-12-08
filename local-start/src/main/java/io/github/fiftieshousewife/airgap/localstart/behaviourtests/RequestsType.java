package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

// The generated class Requests, which sends a behaviour's request to the started application as the explorer sent it:
// its fields, its constructor and the values a test hands it. Sending is RequestsSending's; the result, Ended's.
final class RequestsType {

    static final String NAME = "Requests";
    static final ClassName COOKIE_FILTER = ClassName.get("io.restassured.filter.cookie", "CookieFilter");

    private RequestsType() {
    }

    // forTesting: <Application>ForTesting, which starts the application once for the run and loads a test's data
    static TypeSpec of(final String javaPackage, final ClassName forTesting) {
        final ClassName ended = ClassName.get(javaPackage, EndedType.NAME);
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("Sends a behaviour's request to the started application as the explorer sent it.\n")
                .addFields(constants()).addFields(fields())
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(String.class, "base", Modifier.FINAL)
                        .addStatement("this.base = $T.create(base.endsWith($S) ? base : base + $S)", URI.class, "/",
                                "/").build())
                .addMethod(meeting(ClassName.get(javaPackage, NAME), forTesting))
                .addMethods(RequestsSending.methods(ClassName.get(javaPackage, NAME), ended,
                        ClassName.get(javaPackage, GivenType.NAME))).build();
    }

    // The application's address, the class's cookies, and the headers the next request's operation sends
    private static List<FieldSpec> fields() {
        return Arrays.asList(FieldSpec.builder(URI.class, "base", Modifier.PRIVATE, Modifier.FINAL).build(),
                FieldSpec.builder(COOKIE_FILTER, "cookies", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T()", COOKIE_FILTER).build(),
                FieldSpec.builder(GivenType.TEXTS, "headers", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T<>()", LinkedHashMap.class).build());
    }

    private static List<FieldSpec> constants() {
        return Arrays.asList(constant(int.class, "MOST_REDIRECTS", CodeBlock.of("10")),
                constant(int.class, "TEMPORARY_REDIRECT", CodeBlock.of("307")),
                constant(int.class, "PERMANENT_REDIRECT", CodeBlock.of("308")),
                constant(Pattern.class, "SESSION_ID", CodeBlock.of("$T.compile($S)", Pattern.class,
                        "(?i);jsessionid=[^/]*")));
    }

    // A private constant of a generated class
    static FieldSpec constant(final Class<?> type, final String name, final CodeBlock value) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL).initializer(value)
                .build();
    }

    private static MethodSpec meeting(final ClassName self, final ClassName forTesting) {
        return MethodSpec.methodBuilder("meeting").addModifiers(Modifier.PUBLIC).returns(self).varargs()
                .addParameter(String[].class, "data", Modifier.FINAL)
                .addJavadoc("Loads the data the explorer's request met, each table's in place of its rows.\n\n"
                        + "@param data each as {@code <database>/<table>/<hash>}, a file under {@code airgap/data}\n"
                        + "@return these requests, to send the test's own\n")
                .addStatement("$T.running().load(data)", forTesting).addStatement("return this").build();
    }
}
