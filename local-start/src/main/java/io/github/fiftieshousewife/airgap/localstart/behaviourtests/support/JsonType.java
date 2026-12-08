package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

/**
 * The generated class Json, which writes the JSON body a test sends field by field, in order, byte for byte as the
 * explorer sent it (see JsonCode): text quoted; a number, true, false and null as they are; and a number whose text
 * matters, such as 1.50, as that text.
 */
public final class JsonType {

    public static final String NAME = "Json";
    private static final String TEXT_METHOD = "text";

    private JsonType() {
    }

    /**
     * The class the generated tests write a JSON body with, field by field.
     *
     * @param json its name, in the tests' package
     */
    public static TypeSpec of(final ClassName json) {
        final ClassName value = json.nestedClass("Value");
        final ClassName field = json.nestedClass("Field");
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(constant("SPECIAL", "\"\\\b\f\n\r\t")).addField(constant("LETTERS", "\"\\bfnrt"))
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(json(field))
                .addMethod(joined("{}", ArrayTypeName.of(field), value))
                .addMethod(joined("[]", ArrayTypeName.of(ClassName.OBJECT), value))
                .addMethod(field(field))
                .addMethod(asSent("number", value))
                .addMethod(asSent("unquoted", value))
                .addMethods(Arrays.asList(text(), quoted(), escaped()))
                .addType(HeldText.of(value))
                .addType(HeldText.of(field))
                .build();
    }

    private static MethodSpec json(final ClassName field) {
        return MethodSpec.methodBuilder("json").addModifiers(Modifier.PUBLIC, Modifier.STATIC).varargs()
                .returns(String.class).addParameter(ArrayTypeName.of(field), "fields", Modifier.FINAL)
                .addStatement("return object(fields).toString()").build();
    }

    private static MethodSpec field(final ClassName field) {
        return MethodSpec.methodBuilder("field").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .returns(field).addParameter(String.class, "name", Modifier.FINAL)
                .addParameter(Object.class, "value", Modifier.FINAL)
                .addStatement("return new $T(quoted(name) + $S + text(value))", field, ":").build();
    }

    private static FieldSpec constant(final String name, final String value) {
        return FieldSpec.builder(String.class, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$S", value).build();
    }

    // Each value's text, joined between the brackets: {} for an object of fields, [] for an array of values
    private static MethodSpec joined(final String brackets, final TypeName values, final ClassName value) {
        return MethodSpec.methodBuilder("{}".equals(brackets) ? "object" : "array")
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC).varargs().returns(value)
                .addParameter(values, "values", Modifier.FINAL)
                .addStatement("return new $T($T.stream(values).map($L::text).collect($T.joining($S, $S, $S)))",
                        value, Arrays.class, NAME, Collectors.class, ",", brackets.substring(0, 1),
                        brackets.substring(1)).build();
    }

    private static MethodSpec asSent(final String name, final ClassName value) {
        return MethodSpec.methodBuilder(name).addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(value)
                .addParameter(String.class, TEXT_METHOD, Modifier.FINAL)
                .addStatement("return new $T(text)", value).build();
    }

    private static MethodSpec text() {
        return MethodSpec.methodBuilder(TEXT_METHOD).addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class)
                .addParameter(Object.class, "value", Modifier.FINAL)
                .addStatement("return value instanceof String ? quoted((String) value) : String.valueOf(value)")
                .build();
    }

    // A quote, a backslash and the usual controls escaped by letter, any other control as its code
    private static MethodSpec quoted() {
        return MethodSpec.methodBuilder("quoted").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, TEXT_METHOD, Modifier.FINAL)
                .addStatement("final $T quoted = new $T($S)", StringBuilder.class, StringBuilder.class, "\"")
                .addStatement("text.chars().forEach(character -> quoted.append(escaped((char) character)))")
                .addStatement("return quoted.append('\"').toString()").build();
    }

    private static MethodSpec escaped() {
        return MethodSpec.methodBuilder("escaped").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(char.class, "character", Modifier.FINAL)
                .addStatement("final int known = SPECIAL.indexOf(character)")
                .beginControlFlow("if (known >= 0)").addStatement("return $S + LETTERS.charAt(known)", "\\")
                .endControlFlow()
                .addStatement("return character < ' ' ? String.format($T.ROOT, $S, (int) character)$W"
                        + ": String.valueOf(character)", Locale.class, "\\u%04x").build();
    }
}
