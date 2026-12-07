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
// sub-package airgap of the application's own, and each test class in a package of its path's first word below it,
// airgap.owners, so no package holds more classes than this repo's checks allow.
final class TestClass {

    private static final String SUB_PACKAGE = "airgap";
    private static final String INDENT = "    ";

    private TestClass() {
    }

    static String packageOf(final String main) {
        final int dot = main.lastIndexOf('.');
        return dot < 0 ? "" : main.substring(0, dot) + "." + SUB_PACKAGE;
    }

    // name: the class's name after its sub-package, owners.OwnersEditBehavioursTest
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
                + " local start. The explorer's behaviours in the order it sent them, re-sent before each test\nup to"
                + " the one it sends, so it meets the state the explorer met.").build();
    }

    static JavaFile form(final String main) {
        return file(main, RequestsForm.of(), "Written by airgap's local start. A test's values as one form-encoded"
                + " text, with the dates and given values\nmade when the test runs.").build();
    }

    static JavaFile requests(final String main) {
        return file(main, RequestsType.of(packageOf(main)), "Written by airgap's local start. Sends a behaviour's"
                + " request to the started application as the explorer\nsent it: its values in the query, or as a"
                + " form for a POST, the class's cookies kept, and each redirect\nfollowed.").build();
    }

    // A file of the application's airgap package, said in a comment above it to be generated, since its types are
    // package-private and so carry no Javadoc
    static JavaFile.Builder file(final String main, final TypeSpec type, final String comment) {
        return JavaFile.builder(packageOf(main), type).indent(INDENT).skipJavaLangImports(true)
                .addFileComment(comment);
    }

    // Starts the application once for the run, through <Application>ForTesting, and resets its databases
    private static MethodSpec start(final String main, final ClassName requests) {
        final int dot = main.lastIndexOf('.');
        final ClassName forTesting = ClassName.get(dot < 0 ? "" : main.substring(0, dot),
                main.substring(dot + 1) + "ForTesting");
        return MethodSpec.methodBuilder("start").addModifiers(Modifier.STATIC)
                .addAnnotation(ClassName.get(TestMethod.JUPITER, "BeforeAll"))
                .addStatement("requests = new $T($T.running().reset())", requests, forTesting).build();
    }
}
