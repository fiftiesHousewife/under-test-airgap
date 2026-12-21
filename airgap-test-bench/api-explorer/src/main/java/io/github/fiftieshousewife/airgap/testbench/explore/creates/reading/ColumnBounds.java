package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// The least and greatest number a number column holds: a narrow whole-number type's range, SMALLINT's -32768 to 32767,
// and a decimal's from its digits, DECIMAL(19, 6)'s up to 9999999999999.999999. None for an INTEGER or a BIGINT,
// whose range no value sent nears, nor for a floating-point column
final class ColumnBounds {

    private static final Map<String, Long> WHOLE = wholeRanges();

    private ColumnBounds() {
    }

    static Declared of(final Column column) {
        final String type = String.valueOf(column.getType()).toUpperCase(Locale.ROOT);
        if (WHOLE.containsKey(type)) {
            return bounded(BigDecimal.valueOf(WHOLE.get(type)).negate().subtract(BigDecimal.ONE),
                    BigDecimal.valueOf(WHOLE.get(type)));
        }
        final boolean decimal = type.startsWith("DECIMAL") || type.startsWith("NUMERIC");
        return decimal && column.getSize() > column.getScale() ? bounded(greatest(column).negate(), greatest(column))
                : Declared.none();
    }

    // As many nines as the digits before the point, and after it as many as its scale
    private static BigDecimal greatest(final Column column) {
        return BigDecimal.TEN.pow(column.getSize() - column.getScale())
                .subtract(BigDecimal.ONE.movePointLeft(column.getScale()));
    }

    private static Declared bounded(final BigDecimal least, final BigDecimal greatest) {
        final Map<String, String> limits = new LinkedHashMap<>();
        limits.put("minimum", least.toPlainString());
        limits.put("maximum", greatest.toPlainString());
        return new Declared(false, limits, Collections.emptyList());
    }

    private static Map<String, Long> wholeRanges() {
        final Map<String, Long> ranges = new HashMap<>();
        ranges.put("TINYINT", (long) Byte.MAX_VALUE);
        ranges.put("SMALLINT", (long) Short.MAX_VALUE);
        return ranges;
    }
}
