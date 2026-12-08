package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.lang.model.element.Modifier;

// A test class's file: its setup, before its tests, the sign-in and the creates of the rows they name (see Setups),
// each named in a comment; a test for each of its behaviours, in the order sent, sharing those rows; and its teardown,
// which puts the databases back to the application's reference data, if a statement may have changed them; and the
// files of Requests, which they send with.
// Requests is in the sub-package behaviours of the application's own, and each test class in a package for its group
// below it, behaviours.orders, so no package holds more classes than this repo's checks allow.
final class TestClass {

    private static final String SUB_PACKAGE = "behaviours";
    private static final String INDENT = "    ";
    private static final int MOST_SHOWN = 90;

    private TestClass() {
    }

    static String packageOf(final String main) {
        final int dot = main.lastIndexOf('.');
        return dot < 0 ? "" : main.substring(0, dot) + "." + SUB_PACKAGE;
    }

    // name: the class's name after its sub-package, orders.PlaceAnOrderTest
    static JavaFile of(final String main, final String name, final List<Map<?, ?>> behaviours) {
        final int dot = name.indexOf('.');
        final String parent = packageOf(main);
        return JavaFile.builder(parent.isEmpty() ? name.substring(0, dot) : parent + "." + name.substring(0, dot),
                type(main, name.substring(dot + 1), behaviours)).indent(INDENT).skipJavaLangImports(true)
                .addFileComment("Written by airgap's local start from the explorer's behaviours, in the order sent.")
                .addStaticImport(TestMethod.ASSERTIONS, "assertAll").build();
    }

    private static TypeSpec type(final String main, final String name, final List<Map<?, ?>> behaviours) {
        final ClassName requests = ClassName.get(packageOf(main), RequestsType.NAME);
        final TypeSpec.Builder type = TypeSpec.classBuilder(name)
                .addAnnotation(AnnotationSpec.builder(ClassName.get(TestMethod.JUPITER, "TestMethodOrder"))
                        .addMember("value", "$T.OrderAnnotation.class", ClassName.get(TestMethod.JUPITER,
                                "MethodOrderer")).build())
                .addAnnotation(oneApplication())
                .addField(FieldSpec.builder(requests, "requests", Modifier.PRIVATE, Modifier.STATIC).build())
                .addMethod(setUp(ClassName.get(packageOf(main), SetupType.NAME), behaviours))
                .addMethod(tearDown(ClassName.get(packageOf(main), SetupType.NAME)));
        for (int at = 0; at < behaviours.size(); at++) {
            final Map<?, ?> behaviour = behaviours.get(at);
            type.addMethod(TestMethod.of(at + 1, Values.text(behaviour, BehaviourTests.TEST_NAME, "test"), behaviour));
        }
        return type.build();
    }

    static JavaFile setup(final String main) {
        return file(main, SetupType.of(ClassName.get(packageOf(main), RequestsType.NAME), forTesting(main)),
                "Written by airgap's local start. The requests a test class sends before its tests, the sign-in,"
                        + " as the\nexplorer sent it.").build();
    }

    // settings: the loop's settings file, from the folder the tests run in
    static JavaFile given(final String main, final String settings) {
        return file(main, GivenType.of(settings), "Written by airgap's local start. What the explore settings hold,"
                + " read when the tests run, and the\nrequests' values made from them and from the day.").build();
    }

    static JavaFile ended(final String main) {
        return file(main, EndedType.of(), "Written by airgap's local start. How a request a test sent ended, and the"
                + " test's checks of it.").build();
    }

    static JavaFile requests(final String main) {
        return file(main, RequestsType.of(packageOf(main), forTesting(main)), "Written by airgap's local start."
                + " Sends a behaviour's request to the started application as the explorer\nsent it, with the explore"
                + " settings' headers, the class's cookies kept, and each redirect followed.").build();
    }

    // A file of the application's airgap package, said in a comment above it to be generated, since its types are
    // package-private and so carry no Javadoc
    static JavaFile.Builder file(final String main, final TypeSpec type, final String comment) {
        return JavaFile.builder(packageOf(main), type).indent(INDENT).skipJavaLangImports(true)
                .addFileComment(comment);
    }

    // Starts the application once for the run and sends the setup every test of the class needs
    private static MethodSpec setUp(final ClassName setup, final List<Map<?, ?>> behaviours) {
        final Map<Integer, String> setUp = new TreeMap<>();
        behaviours.forEach(behaviour -> {
            final List<Integer> places = Values.numbers(behaviour, BehaviourTests.SET_UP);
            final List<String> shown = Values.texts(behaviour, BehaviourTests.SET_UP_SHOWN);
            IntStream.range(0, places.size()).forEach(at -> setUp.put(places.get(at), shown.get(at)));
        });
        final MethodSpec.Builder method = MethodSpec.methodBuilder("setUp").addModifiers(Modifier.STATIC)
                .addAnnotation(ClassName.get(TestMethod.JUPITER, "BeforeAll"));
        setUp.values().forEach(shown -> method.addComment("Sends $L",
                shown.length() > MOST_SHOWN ? shown.substring(0, MOST_SHOWN) + "..." : shown));
        return method.addStatement("requests = $T.setUp($L)", setup, setUp.keySet().stream()
                .map(String::valueOf).collect(Collectors.joining(", "))).build();
    }

    private static MethodSpec tearDown(final ClassName setup) {
        return MethodSpec.methodBuilder("tearDown").addModifiers(Modifier.STATIC)
                .addAnnotation(ClassName.get(TestMethod.JUPITER, "AfterAll"))
                .addStatement("$T.tearDown()", setup).build();
    }

    // Every class holds one lock, so a run in parallel can't reset the rows another class is using
    static AnnotationSpec oneApplication() {
        return AnnotationSpec.builder(ClassName.get(TestMethod.JUPITER + ".parallel", "ResourceLock"))
                .addMember("value", "$S", "airgap-application").build();
    }

    static ClassName forTesting(final String main) {
        final int dot = main.lastIndexOf('.');
        return ClassName.get(dot < 0 ? "" : main.substring(0, dot), main.substring(dot + 1) + "ForTesting");
    }
}
