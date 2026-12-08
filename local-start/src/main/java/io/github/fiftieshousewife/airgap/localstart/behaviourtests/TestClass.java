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
import javax.lang.model.element.Modifier;

// A test class's file: the application started once for the run and its databases reset before the class's tests,
// then a test for each of its behaviours; and the files of Requests, which they send with. Requests is in the
// sub-package behaviours of the application's own, and each test class in a package for its group below it,
// behaviours.orders, so no package holds more classes than this repo's checks allow.
final class TestClass {

    private static final String SUB_PACKAGE = "behaviours";
    private static final String INDENT = "    ";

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
                .addAnnotation(AnnotationSpec.builder(ClassName.get(TestMethod.JUPITER + ".parallel", "ResourceLock"))
                        .addMember("value", "$S", "airgap-application").build())
                .addField(FieldSpec.builder(requests, "requests", Modifier.PRIVATE, Modifier.STATIC).build())
                .addMethod(start(main, requests));
        for (int at = 0; at < behaviours.size(); at++) {
            final Map<?, ?> behaviour = behaviours.get(at);
            type.addMethod(TestMethod.of(at + 1, Values.text(behaviour, BehaviourTests.TEST_NAME, "test"), behaviour));
        }
        return type.build();
    }

    static JavaFile explored(final String main) {
        return file(main, ExploredType.of(ClassName.get(packageOf(main), RequestsType.NAME)), "Written by airgap's"
                + " local start. The explorer's requests that may have changed the data, in the order it sent them;"
                + "\neach before a test's own is sent again, unchecked, so the test meets the data the explorer"
                + " met.").build();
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
        return file(main, RequestsType.of(packageOf(main)), "Written by airgap's local start. Sends a behaviour's"
                + " request to the started application as the explorer\nsent it, with the explore settings' headers,"
                + " the class's cookies kept, and each redirect followed.").build();
    }

    // A file of the application's airgap package, said in a comment above it to be generated, since its types are
    // package-private and so carry no Javadoc
    static JavaFile.Builder file(final String main, final TypeSpec type, final String comment) {
        return JavaFile.builder(packageOf(main), type).indent(INDENT).skipJavaLangImports(true)
                .addFileComment(comment);
    }

    // Starts the application once for the run, through <Application>ForTesting, and resets its databases. Every class
    // holds one lock, so a run in parallel can't reset the rows another class is using
    private static MethodSpec start(final String main, final ClassName requests) {
        final int dot = main.lastIndexOf('.');
        final ClassName forTesting = ClassName.get(dot < 0 ? "" : main.substring(0, dot),
                main.substring(dot + 1) + "ForTesting");
        return MethodSpec.methodBuilder("resetTheApplication").addModifiers(Modifier.STATIC)
                .addAnnotation(ClassName.get(TestMethod.JUPITER, "BeforeAll"))
                .addStatement("requests = new $T($T.running().reset().address())", requests, forTesting).build();
    }
}
