package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

// The generated StartingDataTest: a test for each table the application holds, that it held the rows it held as the
// explorer started, when the first test class set up (see SetupType). One that fails says how they differed; a
// behaviour's test that fails beside it may be failing from the data, not the application.
final class StartingDataType {

    static final String NAME = "StartingDataTest";

    private StartingDataType() {
    }

    // start: each table's state at the explorer's start, <database>/<table>@<ranges>
    static JavaFile of(final String main, final List<String> start) {
        final ClassName setup = ClassName.get(TestClass.packageOf(main), SetupType.NAME);
        final TypeSpec.Builder type = TypeSpec.classBuilder(NAME).addAnnotation(TestClass.oneApplication())
                .addMethod(MethodSpec.methodBuilder("setUp").addModifiers(Modifier.STATIC)
                        .addAnnotation(ClassName.get(TestMethod.JUPITER, "BeforeAll"))
                        .addStatement("$T.setUp()", setup).build());
        final Set<String> names = new HashSet<>();
        start.forEach(state -> type.addMethod(test(setup, state.substring(0, state.indexOf('@')), names)));
        return TestClass.file(main, type.build(), "Written by airgap's local start. That each table started with"
                + " the rows it held as the explorer\nstarted.").addStaticImport(TestMethod.ASSERTIONS, "assertEquals")
                .build();
    }

    private static MethodSpec test(final ClassName setup, final String table, final Set<String> names) {
        final String named = methodName(table);
        String unique = named;
        for (int count = 2; !names.add(unique); count++) {
            unique = named + count;
        }
        return MethodSpec.methodBuilder(unique).addAnnotation(ClassName.get(TestMethod.JUPITER, "Test"))
                .addAnnotation(AnnotationSpec.builder(ClassName.get(TestMethod.JUPITER, "DisplayName"))
                        .addMember("value", "$S", table + " starts as the explorer met it").build())
                .addStatement("assertEquals($S, $T.startedAs($S))", "", setup, table).build();
    }

    // bank/m_client: bankMClientStartsAsTheExplorerMetIt
    static String methodName(final String table) {
        final String words = Arrays.stream(table.split("[^A-Za-z0-9]+")).filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining());
        final String name = words + "StartsAsTheExplorerMetIt";
        return Character.isDigit(name.charAt(0)) ? "table" + name
                : Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
