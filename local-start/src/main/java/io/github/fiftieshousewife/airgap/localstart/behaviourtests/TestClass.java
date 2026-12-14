package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ServerErrorTests;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.BaseClassType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.JsonType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.ColumnForm;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWrittenCode;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

// A test class's file, its name's words as its display name, extending the shared CharacterizationTest: the requests
// its tests need sent first, such as the sign-in (see Setups), each a constant of SetupRequests; and a test for each of
// its behaviours. RestAssured's given, SetupRequests' constants and Json's methods are imported statically.
// The shared classes are in the sub-package behaviours of the application's own, and each test class in a package for
// its group below it, behaviours.orders, so no package holds more classes than this repo's checks allow.
final class TestClass {

    private static final String SUB_PACKAGE = "behaviours";
    private static final String INDENT = "    ";
    private static final List<String> JSON_METHODS = Arrays.asList("json", "object", "array", "field", "number",
            "unquoted");
    private static final List<String> MATCHERS = Arrays.asList("containsInAnyOrder", "equalTo", "matchesPattern",
            "notNullValue", "nullValue", "startsWith");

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
        final ClassName json = ClassName.get(parent, JsonType.NAME);
        final Set<String> firsts = firstsOf(behaviours);
        final TypeSpec type = type(name.substring(dot + 1), behaviours, parent);
        final JavaFile.Builder file = JavaFile.builder(parent + "." + name.substring(0, dot), type).indent(INDENT)
                .skipJavaLangImports(true).addStaticImport(TestMethod.REST_ASSURED, "given")
                .addFileComment("Written by airgap's local start from the explorer's behaviours.");
        if (!firsts.isEmpty()) {
            file.addStaticImport(ClassName.get(parent, SupportFiles.SETUP_REQUESTS), firsts.toArray(new String[0]));
        }
        return withStaticImports(file, type.toString(), json).build();
    }

    // assertThat and Hamcrest's matchers, and Json's methods, each that the class's code uses
    private static JavaFile.Builder withStaticImports(final JavaFile.Builder file, final String code,
            final ClassName json) {
        if (code.contains(RowsWrittenCode.MATCHER_ASSERT.canonicalName() + ".assertThat(")) {
            file.addStaticImport(RowsWrittenCode.MATCHER_ASSERT, "assertThat");
        }
        final String[] matchers = usedOf(code, ColumnForm.MATCHERS, MATCHERS);
        if (matchers.length > 0) {
            file.addStaticImport(ColumnForm.MATCHERS, matchers);
        }
        final String[] used = usedOf(code, json, JSON_METHODS);
        return used.length == 0 ? file : file.addStaticImport(json, used);
    }

    private static String[] usedOf(final String code, final ClassName type, final List<String> methods) {
        return methods.stream().filter(method -> code.contains(type.canonicalName() + "." + method + "("))
                .toArray(String[]::new);
    }

    private static String tagOf(final List<Map<?, ?>> behaviours) {
        return behaviours.stream().anyMatch(behaviour -> behaviour.containsKey(ServerErrorTests.EXPECTED_STATUS))
                ? "server-error" : "document-mismatch";
    }

    // parent: the package of the shared classes
    private static TypeSpec type(final String name, final List<Map<?, ?>> behaviours, final String parent) {
        final ClassName json = ClassName.get(parent, JsonType.NAME);
        final TypeSpec.Builder type = TypeSpec.classBuilder(name).superclass(ClassName.get(parent, BaseClassType.NAME))
                .addAnnotation(TestMethod.displayName(sentence(name)));
        if (behaviours.stream().anyMatch(behaviour -> behaviour.containsKey(DocumentMismatchTests.EXPECTED_TO_FAIL))) {
            type.addAnnotation(AnnotationSpec.builder(ClassName.get(BaseClassType.JUPITER, "Tag"))
                    .addMember("value", "$S", tagOf(behaviours)).build());
        }
        final Set<String> firsts = firstsOf(behaviours);
        if (!firsts.isEmpty()) {
            type.addMethod(MethodSpec.methodBuilder("setUp").addModifiers(Modifier.STATIC)
                    .addAnnotation(ClassName.get(BaseClassType.JUPITER, "BeforeAll"))
                    .addStatement("sendFirst($L)", String.join(", ", firsts)).build());
        }
        behaviours.forEach(behaviour -> type.addMethod(TestMethod.of(Values.text(behaviour, BehaviourTests.TEST_NAME,
                "test"), behaviour, json)));
        return type.build();
    }

    // RetrieveAnAccountingClosureTest gives "Retrieve an accounting closure"
    private static String sentence(final String name) {
        final String bare = name.endsWith("Test") ? name.substring(0, name.length() - "Test".length()) : name;
        final String words = Spoken.words(bare);
        return words.isEmpty() ? name : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    // A file of the tests' shared package, its comment saying it is generated
    static JavaFile.Builder file(final String main, final TypeSpec type, final String comment) {
        return JavaFile.builder(packageOf(main), type).indent(INDENT).skipJavaLangImports(true)
                .addFileComment(comment);
    }

    static ClassName forTesting(final String main) {
        final int dot = main.lastIndexOf('.');
        return ClassName.get(dot < 0 ? "" : main.substring(0, dot), main.substring(dot + 1) + "ForTesting");
    }

    // The constants naming the requests the class's tests need sent first
    private static Set<String> firstsOf(final List<Map<?, ?>> behaviours) {
        return behaviours.stream().flatMap(behaviour -> Values.texts(behaviour, BehaviourTests.SET_UP_NAMES).stream())
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
