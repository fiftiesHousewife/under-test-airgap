package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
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
     * @param setup the generated Setup; Given is beside it, and MailedLogin, where the tests replay a login
     * @param login whether the tests replay a login by a mailed code, whose code and token a request may send
     */
    public static TypeSpec of(final ClassName setup, final boolean login) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .addAnnotation(oneApplication())
                .addField(FieldSpec.builder(String.class, "ENDED_AT", Modifier.PUBLIC, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", RedirectsType.ENDED_AT).build())
                .addField(RedirectsType.SPECIFICATION, SESSION, Modifier.PRIVATE, Modifier.STATIC)
                .addMethod(lifecycle("newSession", "BeforeAll").addModifiers(Modifier.STATIC)
                        .addStatement("$L = $T.newSession()", SESSION, setup).build())
                .addMethod(sendFirst(setup))
                .addMethods(rowsWritten(setup))
                .addMethod(applicationSession(setup, login))
                .addMethods(givenValues(setup.peerClass("Given")))
                .addMethods(login ? loginValues(setup) : Collections.emptyList())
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

    // The rows a test expects its request to change, and those it changed, which a test compares with Hamcrest
    private static List<MethodSpec> rowsWritten(final ClassName setup) {
        final ClassName written = setup.peerClass(WrittenRowType.NAME);
        final ClassName expected = setup.peerClass(ExpectedRowType.NAME);
        return Arrays.asList(started(expected, "inserted"), started(expected, "updated"), started(expected, "deleted"),
                helper("rowsWritten").returns(ParameterizedTypeName.get(ClassName.get(List.class), written))
                        .addStatement("return $T.stream($T.rowsWritten()).map($T::of).collect($T.toList())",
                                Arrays.class, setup, written, Collectors.class).build());
    }

    private static MethodSpec started(final ClassName expected, final String change) {
        return helper(ExpectedRowType.startedBy(change)).returns(expected)
                .addParameter(String.class, "table", Modifier.FINAL)
                .addStatement("return new $T(table, $S)", expected, change).build();
    }

    // Every class holds one lock, so a run in parallel can't reset the rows another class is using.
    static AnnotationSpec oneApplication() {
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

    // A new code the login's request asks for, and the token the test's login holds, as a request of the login's own
    // routes sends; the ask may write rows, so the tables the test writes are kept again after it, as they are before
    // its request
    private static List<MethodSpec> loginValues(final ClassName setup) {
        final ClassName mailedLogin = setup.peerClass(MailedLoginType.NAME);
        return Arrays.asList(helper("loginCode").returns(String.class)
                .addStatement("final String code = $T.newCode()", mailedLogin)
                .addStatement("$T.keepRowsOfTablesWritten()", setup).addStatement("return code").build(),
                helper("loginToken").returns(String.class).addStatement("return $T.token()", mailedLogin).build());
    }

    // The session a test's request is sent with; the tables it writes are kept first, as they are before it, once the
    // test has logged in by a mailed code, where it does, so the login's rows are not counted as its request's
    private static MethodSpec applicationSession(final ClassName setup, final boolean login) {
        return helper(APPLICATION).returns(RedirectsType.SPECIFICATION)
                .addCode(login ? CodeBlock.builder().addStatement("$T.token()", setup.peerClass(MailedLoginType.NAME))
                        .build() : CodeBlock.of(""))
                .addStatement("$T.keepRowsOfTablesWritten()", setup)
                .addStatement("return $L", SESSION).build();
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
