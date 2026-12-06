package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;

// A test class's file: the application started once for the run and its databases reset before the class's tests,
// then a test for each of its behaviours; and the file of Requests, which they send with. Both are in the sub-package
// airgap of the application's own, or the default package for an application in it.
final class TestClass {

    private static final String SUB_PACKAGE = "airgap";
    private static final String INDENT = "    ";

    private TestClass() {
    }

    static String packageOf(final String main) {
        final int dot = main.lastIndexOf('.');
        return dot < 0 ? "" : main.substring(0, dot) + "." + SUB_PACKAGE;
    }

    static JavaFile of(final String main, final String name, final List<Map<?, ?>> behaviours) {
        final ClassName requests = ClassName.get(packageOf(main), RequestsType.NAME);
        final TestMethod tests = new TestMethod(requests);
        final MethodNames names = new MethodNames();
        final TypeSpec.Builder type = TypeSpec.classBuilder(name)
                .addJavadoc("Written by airgap's local start from the explorer's behaviours, in the order sent.\n")
                .addAnnotation(AnnotationSpec.builder(ClassName.get(TestMethod.JUPITER, "TestMethodOrder"))
                        .addMember("value", "$T.OrderAnnotation.class", ClassName.get(TestMethod.JUPITER,
                                "MethodOrderer")).build())
                .addField(FieldSpec.builder(requests, "requests", Modifier.PRIVATE, Modifier.STATIC).build())
                .addMethod(start(main, requests));
        for (int at = 0; at < behaviours.size(); at++) {
            type.addMethod(tests.of(at + 1, names.of(behaviours.get(at)), behaviours.get(at)));
        }
        return JavaFile.builder(packageOf(main), type.build()).indent(INDENT)
                .addStaticImport(TestMethod.ASSERTIONS, "assertAll", "assertEquals").build();
    }

    static JavaFile requests(final String main) {
        return JavaFile.builder(packageOf(main), RequestsType.of(packageOf(main))).indent(INDENT).build();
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
