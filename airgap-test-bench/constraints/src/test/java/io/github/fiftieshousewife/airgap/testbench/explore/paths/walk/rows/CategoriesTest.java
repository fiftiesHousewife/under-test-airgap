package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Apply;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class CategoriesTest {

    private static final String CREATE = "(Ljava/lang/String;)Ljava/util/List;";
    private static final List<PathTo> LEND = WalkFixtures.walker()
            .paths(Type.getInternalName(Lend.class), "create", CREATE);
    private static final List<PathTo> APPLY = WalkFixtures.walker()
            .paths(Type.getInternalName(Apply.class), "create", CREATE);
    private static final Categories KINDS = new Categories(new DbRows(WalkFixtures::walker));

    @Test
    @DisplayName("A site that fires when a find gives no row, or on the state of a row alone, is a prerequisite")
    void readsARowsAbsenceOrStateAsAPrerequisite() {
        assertAll(
                () -> assertThat(categories(LEND, "product.not.found")).containsExactly(Category.PREREQUISITE),
                () -> assertThat(categories(LEND, "no.holiday")).containsExactly(Category.PREREQUISITE),
                () -> assertThat(categories(LEND, "client.not.active")).containsExactly(Category.PREREQUISITE));
    }

    @Test
    @DisplayName("A site that fires when a field is left out, and on nothing else in the body, is a required field")
    void readsAFieldLeftOutAsRequired() {
        assertAll(
                () -> assertThat(categories(LEND, "product.required")).containsExactly(Category.REQUIRED),
                () -> assertThat(categories(APPLY, "amount.required")).containsExactly(Category.REQUIRED),
                () -> assertThat(categories(APPLY, "name.required")).containsExactly(Category.REQUIRED));
    }

    @Test
    @DisplayName("A field left out where another body field holds is required only on that condition")
    void readsAFieldLeftOutWhenAnotherHoldsAsConditionallyRequired() {
        assertAll(
                () -> assertThat(categories(LEND, "client.or.group.required"))
                        .containsExactly(Category.CONDITIONALLY_REQUIRED),
                () -> assertThat(categories(LEND, "link.required")).containsExactly(Category.CONDITIONALLY_REQUIRED),
                () -> assertThat(categories(APPLY, "rate.required.when.fixed"))
                        .containsExactly(Category.CONDITIONALLY_REQUIRED),
                () -> assertThat(categories(APPLY, "currency.required.with.rate"))
                        .containsExactly(Category.CONDITIONALLY_REQUIRED));
    }

    @Test
    @DisplayName("A check that reads one field and nothing stored is a simple validation, whatever came before it")
    void readsACheckOnOneFieldAsSimple() {
        assertAll(
                () -> assertThat(categories(APPLY, "amount.positive")).containsExactly(Category.SIMPLE),
                () -> assertThat(categories(APPLY, "rate.too.high")).containsExactly(Category.SIMPLE),
                () -> assertThat(categories(LEND, "charges.not.supported")).containsExactly(Category.SIMPLE),
                () -> assertThat(categories(APPLY, "total.not.a.number")).containsExactly(Category.SIMPLE),
                () -> assertThat(categories(APPLY, "fee.amount.negative")).containsExactly(Category.SIMPLE),
                () -> assertThat(categories(APPLY, "start.not.a.date")).containsExactly(Category.SIMPLE));
    }

    @Test
    @DisplayName("A check that reads several fields, or a field against rows, is a complex validation")
    void readsACheckOnSeveralFieldsOrOnRowsAsComplex() {
        assertAll(
                () -> assertThat(categories(APPLY, "start.after.end")).containsExactly(Category.COMPLEX),
                () -> assertThat(categories(LEND, "date.on.holiday")).containsExactly(Category.COMPLEX));
    }

    @Test
    @DisplayName("A list or an object read only to reach a field within it isn't a field the check checks")
    void leavesOutAFieldThatOnlyHoldsAnother() {
        assertThat(CheckedFields.withoutHolders(new HashSet<>(Arrays.asList("charges", "charges[].type", "address",
                "address.city", "amount")))).containsExactlyInAnyOrder("charges[].type", "address.city", "amount");
    }

    private static Set<Category> categories(final List<PathTo> paths, final String message) {
        return paths.stream()
                .filter(p -> String.valueOf(p.getSite().getArguments()).contains("\"" + message + "\""))
                .map(KINDS::of)
                .collect(Collectors.toSet());
    }
}
