package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.lang.model.element.Modifier;

/**
 * The generated class WrittenRow: a row a test's request inserted, updated or deleted, as the stand-in read it, with
 * its table, its change and its columns, which a test's ExpectedRow matches (see ExpectedRowType). It prints as a
 * test's code does, {@code rowUpdatedIn("orders").column("status", equalTo("cancelled"))}, so Hamcrest's message
 * reads as the test does, each value's quotes and backslashes escaped so it can be pasted into one.
 */
public final class WrittenRowType {

    public static final String NAME = "WrittenRow";
    static final ParameterizedTypeName COLUMNS = ParameterizedTypeName.get(Map.class, String.class, String.class);

    private WrittenRowType() {
    }

    /** @param self the class itself */
    public static TypeSpec of(final ClassName self) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(String.class, "tableName", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "changeMade", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(COLUMNS, "values", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T<>()", LinkedHashMap.class).build())
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE)
                        .addParameter(String.class, "table", Modifier.FINAL)
                        .addParameter(String.class, "change", Modifier.FINAL)
                        .addStatement("this.tableName = table").addStatement("this.changeMade = change").build())
                .addMethod(of(self, "parts"))
                .addMethod(read("table", TypeName.get(String.class)).addStatement("return tableName").build())
                .addMethod(read("change", TypeName.get(String.class)).addStatement("return changeMade").build())
                .addMethod(read("columns", COLUMNS).addStatement("return $T.unmodifiableMap(values)",
                        Collections.class).build())
                .addMethod(printed(self))
                .build();
    }

    // A row as the stand-in writes it: its table, its change, then each column and its value in turn
    private static MethodSpec of(final ClassName self, final String parts) {
        return MethodSpec.methodBuilder("of").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(self)
                .addParameter(String[].class, parts, Modifier.FINAL)
                .addStatement("final $T row = new $T($L[0], $L[1])", self, self, parts, parts)
                .beginControlFlow("for (int at = 2; at + 1 < $L.length; at += 2)", parts)
                .addStatement("row.values.put($L[at], $L[at + 1])", parts, parts)
                .endControlFlow()
                .addStatement("return row").build();
    }

    private static MethodSpec.Builder read(final String name, final TypeName type) {
        return MethodSpec.methodBuilder(name).returns(type);
    }

    // rowUpdatedIn("orders")
    //         .column("status", equalTo("cancelled"))
    private static MethodSpec printed(final ClassName self) {
        return MethodSpec.methodBuilder("toString").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addStatement("final $T text = new $T($T.format($T.ROOT, $S,$W $T.startedBy(changeMade),"
                        + "$W tableName))",
                        StringBuilder.class, StringBuilder.class, String.class, Locale.class, "%s(\"%s\")",
                        self.peerClass(ExpectedRowType.NAME))
                .addStatement("values.forEach((column, value) ->$W text.append($T.format($T.ROOT,$W $S, column,$W"
                        + " value == null ? $S :$W $T.format($T.ROOT, $S,$W value.replace($S, $S).replace($S, $S)))))",
                        String.class, Locale.class, "%n        .column(\"%s\", %s)", "nullValue()", String.class,
                        Locale.class, "equalTo(\"%s\")", "\\", "\\\\", "\"", "\\\"")
                .addStatement("return text.toString()").build();
    }
}
