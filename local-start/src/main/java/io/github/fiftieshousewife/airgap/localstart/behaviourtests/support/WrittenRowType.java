package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.element.Modifier;

/**
 * The generated class WrittenRow: a row a test expects its request inserted, updated or deleted, with each column it
 * compares, as {@code inserted("tenant/rates").with("name", "new")} reads. The stand-in compares it with the rows the
 * request changed, as text.
 */
public final class WrittenRowType {

    public static final String NAME = "WrittenRow";

    private WrittenRowType() {
    }

    /** @param self the class itself, which {@code with} returns */
    public static TypeSpec of(final ClassName self) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(FieldSpec.builder(ParameterizedTypeName.get(List.class, String.class), "parts",
                        Modifier.PRIVATE, Modifier.FINAL).initializer("new $T<>()", ArrayList.class).build())
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(String.class, "table", Modifier.FINAL)
                        .addParameter(String.class, "change", Modifier.FINAL)
                        .addStatement("parts.add(table)").addStatement("parts.add(change)").build())
                .addMethod(MethodSpec.methodBuilder("with").addModifiers(Modifier.PUBLIC).returns(self)
                        .addParameter(String.class, "column", Modifier.FINAL)
                        .addParameter(Object.class, "value", Modifier.FINAL)
                        .addStatement("parts.add(column)")
                        .addStatement("parts.add(value == null ? null : String.valueOf(value))")
                        .addStatement("return this").build())
                .addMethod(MethodSpec.methodBuilder("asArray").returns(String[].class)
                        .addStatement("return parts.toArray(new String[0])").build())
                .build();
    }
}
