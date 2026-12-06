package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import javax.lang.model.element.Modifier;

// The generated Requests.Ended: a request's status, and where it ended once each redirect was followed.
final class EndedType {

    static final String NAME = "Ended";

    private EndedType() {
    }

    static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.STATIC, Modifier.FINAL)
                .addJavadoc("A request's status, and where it ended once each redirect was followed.\n")
                .addField(int.class, "status", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "at", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder().addParameter(int.class, "status", Modifier.FINAL)
                        .addParameter(String.class, "at", Modifier.FINAL)
                        .addStatement("this.status = status").addStatement("this.at = at").build())
                .addMethod(getter("status", int.class)).addMethod(getter("at", String.class)).build();
    }

    private static MethodSpec getter(final String name, final Class<?> type) {
        return MethodSpec.methodBuilder(name).returns(type).addStatement("return $N", name).build();
    }
}
