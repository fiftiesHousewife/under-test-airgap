package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import static org.assertj.core.api.Assertions.assertThat;

import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

// A column's form is written so a test class that imports Hamcrest's matcher statically calls it by its name alone
class ColumnFormTest {

    @Test
    void isCalledByItsNameAloneWhereItsMatcherIsImportedStatically() {
        final MethodSpec compared = MethodSpec.methodBuilder("compared").addStatement("$L", ColumnForm.randomKey(20)
                .code()).addStatement("$L", ColumnForm.made().code()).build();
        final JavaFile file = JavaFile.builder("org.example", TypeSpec.classBuilder("Rows").addMethod(compared).build())
                .addStaticImport(ColumnForm.MATCHERS, "matchesPattern", "notNullValue").build();

        assertThat(file.toString()).contains("matchesPattern(\"[0-9A-Za-z]{20}\");", "notNullValue();")
                .doesNotContain("    Matchers.");
    }
}
