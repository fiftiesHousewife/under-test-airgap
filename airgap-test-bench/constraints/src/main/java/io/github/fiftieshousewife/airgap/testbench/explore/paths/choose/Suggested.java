package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

// The values one part of a condition suggests: a number, and one either side of it; a text other than the field's own
// name; each item of a set
final class Suggested {

    private Suggested() {
    }

    static List<Object> by(final Expression part, final FieldPath field) {
        if (!(part instanceof Constant)) {
            return Collections.emptyList();
        }
        final Object held = held(part);
        if (held instanceof Collection) {
            return new ArrayList<>((Collection<?>) held);
        }
        if (held instanceof LocalDate) {
            return Arrays.asList(held, ((LocalDate) held).plusDays(1), ((LocalDate) held).minusDays(1));
        }
        return held instanceof Number ? around(new BigDecimal(held.toString())) : text(held, field);
    }

    // A text other than the field's own name, which a message or a read names it by
    private static List<Object> text(final Object held, final FieldPath field) {
        final boolean usable = held instanceof String && !((String) held).isEmpty() && !held.equals(field.last());
        return usable ? Collections.singletonList(held) : Collections.emptyList();
    }

    static Object held(final Expression part) {
        return part instanceof Constant ? ((Constant) part).getHeld() : null;
    }

    static Optional<Object> ofKind(final String kind) {
        if ("object".equals(kind)) {
            return Optional.of(new LinkedHashMap<String, Object>());
        }
        return "array".equals(kind) ? Optional.of(new ArrayList<>()) : Optional.empty();
    }

    private static List<Object> around(final BigDecimal number) {
        final List<Object> values = new ArrayList<>();
        for (final BigDecimal each : new BigDecimal[] {number, number.add(BigDecimal.ONE),
            number.subtract(BigDecimal.ONE)}) {
            values.add(plain(each));
        }
        return values;
    }

    // A whole number as a long, so the body sends 12 rather than 12.0
    private static Object plain(final BigDecimal number) {
        return number.stripTrailingZeros().scale() <= 0 ? (Object) number.longValueExact() : number;
    }
}
