package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.lang.model.element.Modifier;

/**
 * The generated class ExpectedRow: a Hamcrest matcher of a row a test expects its request wrote, built as
 * {@code rowUpdatedIn("orders").column("status", "cancelled")}. It matches a WrittenRow of the same table and change
 * whose every column it names matches: a value is compared as text, and a matcher, such as {@code notNullValue()},
 * as it is. A column the row lacks doesn't match.
 */
public final class ExpectedRowType {

    public static final String NAME = "ExpectedRow";
    private static final String HAMCREST = "org.hamcrest";
    private static final ClassName MATCHER = ClassName.get(HAMCREST, "Matcher");
    private static final ClassName DESCRIPTION = ClassName.get(HAMCREST, "Description");
    private static final TypeName ANY_MATCHER = ParameterizedTypeName.get(MATCHER, WildcardTypeName.subtypeOf(
            Object.class));

    private ExpectedRowType() {
    }

    /**
     * @param change inserted, updated or deleted
     * @return the base class's method that starts an expected row of that change, rowInsertedIn
     */
    public static String startedBy(final String change) {
        return String.format(Locale.ROOT, "row%s%sIn", change.substring(0, 1).toUpperCase(Locale.ROOT),
                change.substring(1));
    }

    /** @param self the class itself, beside the generated WrittenRow */
    public static TypeSpec of(final ClassName self) {
        final ClassName row = self.peerClass(WrittenRowType.NAME);
        return started(row)
                .addMethod(column(self).addParameter(Object.class, "value", Modifier.FINAL)
                        .addStatement("return column(column, $T.equalTo(value == null ? null : String.valueOf(value)))",
                                ClassName.get(HAMCREST, "Matchers")).build())
                .addMethod(column(self).addParameter(ANY_MATCHER, "matcher", Modifier.FINAL)
                        .addStatement("columns.put(column.toLowerCase($T.ROOT), matcher)", Locale.class)
                        .addStatement("return this").build())
                .addMethod(matches(row)).addMethod(holds(row)).addMethod(startedByChange()).addMethod(described())
                .build();
    }

    // Its table, its change and the matcher of each column it names
    private static TypeSpec.Builder started(final ClassName row) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(ParameterizedTypeName.get(ClassName.get(HAMCREST, "TypeSafeDiagnosingMatcher"), row))
                .addField(String.class, "table", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "change", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(ParameterizedTypeName.get(ClassName.get(Map.class),
                        ClassName.get(String.class), ANY_MATCHER), "columns", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T<>()", LinkedHashMap.class).build())
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC)
                        .addParameter(String.class, "table", Modifier.FINAL)
                        .addParameter(String.class, "change", Modifier.FINAL)
                        .addStatement("this.table = table").addStatement("this.change = change").build());
    }

    private static MethodSpec.Builder column(final ClassName self) {
        return MethodSpec.methodBuilder("column").addModifiers(Modifier.PUBLIC).returns(self)
                .addParameter(String.class, "column", Modifier.FINAL);
    }

    private static MethodSpec matches(final ClassName row) {
        return MethodSpec.methodBuilder("matchesSafely").addAnnotation(Override.class)
                .addModifiers(Modifier.PROTECTED).returns(boolean.class)
                .addParameter(row, "row", Modifier.FINAL).addParameter(DESCRIPTION, "mismatch", Modifier.FINAL)
                .beginControlFlow("if (!table.equals(row.table()) || !change.equals(row.change()))")
                .addStatement("mismatch.appendText($S).appendText(row.toString())", "was ")
                .addStatement("return false").endControlFlow()
                .addStatement("return columns.entrySet().stream().allMatch(column -> holds(row, column.getKey(),"
                        + "$W mismatch))").build();
    }

    // Whether the row holds a value of the column that its matcher matches, describing why not if it doesn't
    private static MethodSpec holds(final ClassName row) {
        return MethodSpec.methodBuilder("holds").addModifiers(Modifier.PRIVATE).returns(boolean.class)
                .addParameter(row, "row", Modifier.FINAL).addParameter(String.class, "column", Modifier.FINAL)
                .addParameter(DESCRIPTION, "mismatch", Modifier.FINAL)
                .beginControlFlow("if (!row.columns().containsKey(column))")
                .addStatement("mismatch.appendText($T.format($T.ROOT, $S, column))", String.class, Locale.class,
                        "had no column %s")
                .addStatement("return false").endControlFlow()
                .addStatement("final String value = row.columns().get(column)")
                .beginControlFlow("if (columns.get(column).matches(value))").addStatement("return true")
                .endControlFlow()
                .addStatement("mismatch.appendText($T.format($T.ROOT, $S, column))", String.class, Locale.class,
                        "column %s ")
                .addStatement("columns.get(column).describeMismatch(value, mismatch)")
                .addStatement("return false").build();
    }

    // inserted: rowInsertedIn, the method of the base class that starts such a row, as startedBy names it
    private static MethodSpec startedByChange() {
        return MethodSpec.methodBuilder("startedBy").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "change", Modifier.FINAL)
                .addStatement("return $T.format($T.ROOT, $S, change.substring(0, 1).toUpperCase($T.ROOT),"
                        + "$W change.substring(1))", String.class, Locale.class, "row%s%sIn", Locale.class).build();
    }

    // rowUpdatedIn("orders")
    //         .column("status", "cancelled")
    private static MethodSpec described() {
        return MethodSpec.methodBuilder("describeTo").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                .addParameter(DESCRIPTION, "description", Modifier.FINAL)
                .addStatement("description.appendText($T.format($T.ROOT, $S,$W startedBy(change),$W table))",
                        String.class, Locale.class, "%s(\"%s\")")
                .addStatement("columns.forEach((column, matcher) ->$W description.appendText($T.format($T.ROOT,$W $S,"
                        + "$W column)).appendDescriptionOf(matcher).appendText($S))", String.class, Locale.class,
                        "%n        .column(\"%s\", ", ")")
                .build();
    }
}
