package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javax.lang.model.element.Modifier;

/**
 * The generated class WrittenRow: a row a request inserted, updated or deleted, with its columns, as
 * {@code inserted("tenant/rates").with("name", "new")} reads, which a test compares with AssertJ. Two rows are equal
 * when they are of the same table and change and one holds every column of the other with the same value, so a test
 * names only the columns it compares; it prints as the test's code does, so AssertJ's message reads as the test does.
 */
public final class WrittenRowType {

    public static final String NAME = "WrittenRow";
    private static final ParameterizedTypeName COLUMNS = ParameterizedTypeName.get(Map.class, String.class,
            String.class);

    private WrittenRowType() {
    }

    /** @param self the class itself, which {@code with} returns */
    public static TypeSpec of(final ClassName self) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(String.class, "table", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "change", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(COLUMNS, "columns", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T<>()", LinkedHashMap.class).build())
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(String.class, "table", Modifier.FINAL)
                        .addParameter(String.class, "change", Modifier.FINAL)
                        .addStatement("this.table = table").addStatement("this.change = change").build())
                .addMethod(MethodSpec.methodBuilder("with").addModifiers(Modifier.PUBLIC).returns(self)
                        .addParameter(String.class, "column", Modifier.FINAL)
                        .addParameter(Object.class, "value", Modifier.FINAL)
                        .addStatement("columns.put(column.toLowerCase($T.ROOT), value == null ? null"
                                + " : String.valueOf(value))", Locale.class)
                        .addStatement("return this").build())
                .addMethod(of(self, "parts"))
                .addMethods(equality(self))
                .build();
    }

    // A row as the stand-in writes it: its table, its change, then each column and its value in turn
    private static MethodSpec of(final ClassName self, final String parts) {
        return MethodSpec.methodBuilder("of").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(self)
                .addParameter(String[].class, parts, Modifier.FINAL)
                .addStatement("final $T row = new $T($L[0], $L[1])", self, self, parts, parts)
                .beginControlFlow("for (int at = 2; at + 1 < $L.length; at += 2)", parts)
                .addStatement("row.columns.put($L[at], $L[at + 1])", parts, parts)
                .endControlFlow()
                .addStatement("return row").build();
    }

    // equals, hashCode and toString
    private static List<MethodSpec> equality(final ClassName self) {
        return Arrays.asList(MethodSpec.methodBuilder("equals").addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC).returns(boolean.class)
                        .addParameter(Object.class, "other", Modifier.FINAL)
                        .beginControlFlow("if (!(other instanceof $T))", self).addStatement("return false")
                        .endControlFlow()
                        .addStatement("final $T row = ($T) other", self, self)
                        .addStatement("return table.equals(row.table) && change.equals(row.change)"
                                + " && (holds(row) || row.holds(this))").build(),
                MethodSpec.methodBuilder("holds").addModifiers(Modifier.PRIVATE).returns(boolean.class)
                        .addParameter(self, "other", Modifier.FINAL)
                        .addStatement("return other.columns.entrySet().stream().allMatch(column ->"
                                + " columns.containsKey(column.getKey())$W&& $T.equals(columns.get(column.getKey()),"
                                + " column.getValue()))", Objects.class).build(),
                MethodSpec.methodBuilder("hashCode").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                        .returns(int.class).addStatement("return $T.hash(table, change)", Objects.class).build(),
                printed());
    }

    // updated("shop/orders")
    //         .with("status", "cancelled")
    private static MethodSpec printed() {
        return MethodSpec.methodBuilder("toString").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addStatement("final $T text = new $T($T.format($T.ROOT, $S, change, table))",
                        StringBuilder.class, StringBuilder.class, String.class, Locale.class, "%s(\"%s\")")
                .addStatement("columns.forEach((column, value) -> text.append($T.format($T.ROOT, $S, column,$W"
                        + " value == null ? $S : '\"' + value + '\"')))", String.class, Locale.class,
                        "%n        .with(\"%s\", %s)", "null")
                .addStatement("return text.toString()").build();
    }
}
