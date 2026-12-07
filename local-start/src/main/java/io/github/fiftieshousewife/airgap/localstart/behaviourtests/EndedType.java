package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import javax.lang.model.element.Modifier;

// The generated Requests.Ended: a request's status, where it ended once each redirect was followed, and a test's
// checks of both.
final class EndedType {

    static final String NAME = "Ended";
    private static final ClassName EXECUTABLE = ClassName.get(TestMethod.JUPITER + ".function", "Executable");

    private EndedType() {
    }

    static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                .addJavadoc("How a request ended: its status, and where once each redirect was followed.\n")
                .addField(int.class, "statusCode", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "endedAt", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder().addParameter(int.class, "statusCode", Modifier.FINAL)
                        .addParameter(String.class, "endedAt", Modifier.FINAL)
                        .addStatement("this.statusCode = statusCode").addStatement("this.endedAt = endedAt").build())
                .addMethod(getter("status", "statusCode", int.class))
                .addMethod(getter("at", "endedAt", String.class)).addMethod(answered()).build();
    }

    // The checks of a test: the status and where the request ended, as approved
    private static MethodSpec answered() {
        return MethodSpec.methodBuilder("answered").addModifiers(Modifier.PUBLIC).returns(ArrayTypeName.of(EXECUTABLE))
                .addJavadoc("@param status the approved status\n@param at where the request ended, as approved\n"
                        + "@return the checks of both, for assertAll\n")
                .addParameter(int.class, "status", Modifier.FINAL).addParameter(String.class, "at", Modifier.FINAL)
                .addStatement("return new $T[] {() -> $T.assertEquals(status, statusCode),$W"
                        + "() -> $T.assertEquals(at, endedAt)}", EXECUTABLE, TestMethod.ASSERTIONS,
                        TestMethod.ASSERTIONS).build();
    }

    private static MethodSpec getter(final String name, final String field, final Class<?> type) {
        return MethodSpec.methodBuilder(name).returns(type).addStatement("return $N", field).build();
    }
}
