package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import javax.lang.model.element.Modifier;

/**
 * The generated class CharacterizationTest, which every generated test class extends: the session a class's tests
 * send with, made before them; the data each test met, loaded before it from the fixture beside its class, by its
 * method's name; and the databases put back after it, so the tests run in any order. What it does it hands to the
 * generated Setup and Given, named here.
 */
public final class BaseClassType {

    public static final String NAME = "CharacterizationTest";
    public static final String JUPITER = "org.junit.jupiter.api";
    private static final String APPLICATION = "application";
    private static final String SESSION = "session";

    private BaseClassType() {
    }

    /**
     * The abstract class every generated test class extends.
     *
     * @param setup the generated Setup; Given is beside it
     */
    public static TypeSpec of(final ClassName setup) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(oneApplication())
                .addField(FieldSpec.builder(String.class, "ENDED_AT", Modifier.PUBLIC, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", RedirectsType.ENDED_AT).build())
                .addField(RedirectsType.SPECIFICATION, SESSION, Modifier.PRIVATE, Modifier.STATIC)
                .addMethod(lifecycle("newSession", "BeforeAll").addModifiers(Modifier.STATIC)
                        .addStatement("$L = $T.newSession()", SESSION, setup).build())
                .addMethod(sendFirst(setup))
                .addMethods(rowsWritten(setup))
                .addMethod(helper(APPLICATION)
                        .returns(RedirectsType.SPECIFICATION).addStatement("return $L", SESSION).build())
                .addMethods(givenValues(setup.peerClass("Given")))
                .addMethod(lifecycle("loadData", "BeforeEach").addParameter(ClassName.get(JUPITER, "TestInfo"),
                        "test", Modifier.FINAL).addStatement("$T.load(getClass(), test.getTestMethod().map($T::getName)"
                        + ".orElse($S))", setup, Method.class, "").build())
                .addMethod(lifecycle("revert", "AfterEach").addStatement("$T.tearDown()", setup).build())
                .build();
    }

    // Sends the requests a test's request needs first, by their places in the setup
    private static MethodSpec sendFirst(final ClassName setup) {
        return helper("sendFirst").varargs().addParameter(int[].class, "places", Modifier.FINAL)
                .addStatement("$T.send($L, places)", setup, SESSION).build();
    }

    // Keeping the tables a request will write before it, the rows a test expects it to change, and the check of them
    private static List<MethodSpec> rowsWritten(final ClassName setup) {
        final ClassName row = setup.peerClass(WrittenRowType.NAME);
        return Arrays.asList(helper("watching").varargs().addParameter(String[].class, "tables", Modifier.FINAL)
                        .addStatement("$T.watch(tables)", setup).build(),
                changed(row, "inserted"), changed(row, "updated"), changed(row, "deleted"),
                helper("assertRowsWritten").varargs().addParameter(ArrayTypeName.of(row), "rows", Modifier.FINAL)
                        .addStatement("final String[] differing = $T.differingRows($T.stream(rows).map($T::asArray)"
                                + "$W.toArray(String[][]::new))", setup, Arrays.class, row)
                        .beginControlFlow("if (differing.length > 0)")
                        .addStatement("$T.fail(String.join($S, differing))", ClassName.get(JUPITER, "Assertions"), "\n")
                        .endControlFlow().build());
    }

    private static MethodSpec changed(final ClassName row, final String change) {
        return helper(change).returns(row).addParameter(String.class, "table", Modifier.FINAL)
                .addStatement("return new $T(table, $S)", row, change).build();
    }

    /** Every class holds one lock, so a run in parallel can't reset the rows another class is using. */
    public static AnnotationSpec oneApplication() {
        return AnnotationSpec.builder(ClassName.get(JUPITER + ".parallel", "ResourceLock"))
                .addMember("value", "$S", "airgap-application").build();
    }

    // The values a test's request is filled with when it runs, from the generated Given
    private static List<MethodSpec> givenValues(final ClassName given) {
        return Arrays.asList(texts("givenValue", "name").addStatement("return $T.value(name)", given).build(),
                helper("today").returns(String.class).addParameter(int.class, "days", Modifier.FINAL)
                        .addStatement("return $T.today(days)", given).build(),
                texts("encoded", "value").addStatement("return $T.encoded(value)", given).build());
    }

    private static MethodSpec.Builder lifecycle(final String name, final String annotation) {
        return MethodSpec.methodBuilder(name).addModifiers(Modifier.PROTECTED)
                .addAnnotation(ClassName.get(JUPITER, annotation));
    }

    private static MethodSpec.Builder helper(final String name) {
        return MethodSpec.methodBuilder(name).addModifiers(Modifier.PROTECTED, Modifier.STATIC);
    }

    // A helper from one text to another
    private static MethodSpec.Builder texts(final String name, final String parameter) {
        return helper(name).returns(String.class).addParameter(String.class, parameter, Modifier.FINAL);
    }
}
