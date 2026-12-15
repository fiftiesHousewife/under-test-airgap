package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A run of a statement whose shape writes a list as one placeholder, bound a value for each of the list's items
class ShapeListsTest {

    private static final String BY_ID_AND_TYPES = "SELECT \"id\" FROM \"m_product\" WHERE((\"id\" = ?) AND"
            + "(\"product_type\" IN(?)))";

    @Test
    void readsTheValuesTheListTookAtTheListsPlaceInTheShape() {
        final List<Integer> places = new RecordReader().read(String.join("\n", statement(BY_ID_AND_TYPES),
                values("1000005", "200", "300"))).stream().filter(Ran.class::isInstance).map(Ran.class::cast)
                .flatMap(ran -> ran.getBound().stream()).map(BoundValue::getPosition).collect(Collectors.toList());

        assertThat(places).containsExactly(1, 2, 2);
    }

    @Test
    void findsTheOneListAmongTheBoundPlaceholders() {
        final List<String> kinds = List.of("param", "literal", "param");

        assertAll(() -> assertThat(ShapeLists.boundListAt("SELECT 1 WHERE a = ? AND b = ? AND c IN (?)", kinds))
                        .isEqualTo(1),
                () -> assertThat(ShapeLists.boundListAt("SELECT 1 WHERE a IN (?) AND c IN (?)", List.of("param",
                        "param"))).isEqualTo(ShapeLists.NONE),
                () -> assertThat(ShapeLists.boundListAt("SELECT 1 WHERE a = ?", List.of("param")))
                        .isEqualTo(ShapeLists.NONE));
    }

    private static String statement(final String sql) {
        return String.format(Locale.ROOT, "{\"line\":\"statement\",\"id\":\"s\",\"sql\":\"%s\","
                + "\"placeholders\":[\"param\",\"param\"]}", sql.replace("\"", "\\\""));
    }

    private static String values(final String... bound) {
        final StringBuilder each = new StringBuilder();
        for (int at = 0; at < bound.length; at++) {
            each.append(at == 0 ? "" : ",").append(String.format(Locale.ROOT,
                    "{\"position\":%d,\"value\":\"%s\"}", at + 1, bound[at]));
        }
        return String.format(Locale.ROOT, "{\"line\":\"values\",\"id\":\"s\",\"thread\":\"t\",\"values\":[%s]}",
                each);
    }
}
