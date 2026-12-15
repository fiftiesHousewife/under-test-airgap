package io.github.fiftieshousewife.airgap.testbench.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.testbench.behaviourtests.support.BaseClassType;
import java.util.List;
import javax.lang.model.element.Modifier;

// The generated StartingDataTest: one test for each table the application holds, that it held the rows it held as the
// explorer started, when the first test class made its session (see SetupType). One that fails says how they
// differed; a behaviour's test that fails beside it may be failing from the data, not the application.
final class StartingDataType {

    static final String NAME = "StartingDataTest";

    private static final String PARAMS = "org.junit.jupiter.params";

    private StartingDataType() {
    }

    static JavaFile of(final String main) {
        final ClassName setup = ClassName.get(TestClass.packageOf(main), SetupType.NAME);
        final TypeSpec type = TypeSpec.classBuilder(NAME)
                .superclass(ClassName.get(TestClass.packageOf(main), BaseClassType.NAME))
                .addMethod(MethodSpec.methodBuilder("startsAsTheExplorerMetIt")
                        .addAnnotation(AnnotationSpec.builder(ClassName.get(PARAMS, "ParameterizedTest"))
                                .addMember("name", "$S", "{0} starts as the explorer met it").build())
                        .addAnnotation(AnnotationSpec.builder(ClassName.get(PARAMS + ".provider", "MethodSource"))
                                .addMember("value", "$S", "tables").build())
                        .addParameter(String.class, "table", Modifier.FINAL)
                        .addStatement("assertEquals($S, $T.startedAs(table))", "", setup).build())
                .addMethod(MethodSpec.methodBuilder("tables").addModifiers(Modifier.STATIC)
                        .returns(ParameterizedTypeName.get(List.class, String.class))
                        .addStatement("return $T.tables()", setup).build())
                .build();
        return TestClass.file(main, type, "Written by airgap's the test bench. That each table started with"
                + " the rows it held as the explorer\nstarted.")
                .addStaticImport(ClassName.get(BaseClassType.JUPITER, "Assertions"), "assertEquals").build();
    }
}
