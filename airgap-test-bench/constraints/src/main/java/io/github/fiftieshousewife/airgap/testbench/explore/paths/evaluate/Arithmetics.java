package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BinaryOperator;

// The arithmetic bytecode does, on numbers of any type: a result the operands can't give, as a division by zero, is
// undecided
final class Arithmetics {

    private static final Map<String, BinaryOperator<BigDecimal>> BY_OPERATOR = operators();

    private Arithmetics() {
    }

    static Value of(final String operator, final Value left, final Value right) {
        if (right == null) {
            return left.then(value -> one(operator, value));
        }
        if (!left.isDecided() || !right.isDecided()) {
            return Value.undecided();
        }
        return "[]".equals(operator) ? item(left, right) : two(operator, left, right);
    }

    private static Value two(final String operator, final Value left, final Value right) {
        final Optional<BigDecimal> leftNumber = left.held().flatMap(Truth::number);
        final Optional<BigDecimal> rightNumber = right.held().flatMap(Truth::number);
        if (!leftNumber.isPresent() || !rightNumber.isPresent() || !BY_OPERATOR.containsKey(operator)) {
            return Value.undecided();
        }
        return computed(operator, leftNumber.get(), rightNumber.get());
    }

    private static Value computed(final String operator, final BigDecimal left, final BigDecimal right) {
        try {
            return Value.of(BY_OPERATOR.get(operator).apply(left, right));
        } catch (final ArithmeticException undefined) {
            return Value.undecided();
        }
    }

    private static Value one(final String operator, final Object value) {
        if ("length".equals(operator) && value instanceof Collection) {
            return Value.of(((Collection<?>) value).size());
        }
        final Optional<BigDecimal> number = Truth.number(value);
        return "negated".equals(operator) && number.isPresent() ? Value.of(number.get().negate()) : Value.undecided();
    }

    private static Value item(final Value array, final Value index) {
        final Optional<List<?>> items = array.asArray();
        final Optional<BigDecimal> at = index.held().flatMap(Truth::number);
        if (!items.isPresent() || !at.isPresent() || at.get().intValue() >= items.get().size()) {
            return Value.undecided();
        }
        return Value.of(items.get().get(at.get().intValue()));
    }

    private static Map<String, BinaryOperator<BigDecimal>> operators() {
        final Map<String, BinaryOperator<BigDecimal>> operators = new HashMap<>();
        operators.put("+", BigDecimal::add);
        operators.put("-", BigDecimal::subtract);
        operators.put("*", BigDecimal::multiply);
        operators.put("/", (left, right) -> left.divide(right, MathContext.DECIMAL64));
        operators.put("%", BigDecimal::remainder);
        operators.put("compare", (left, right) -> BigDecimal.valueOf(left.compareTo(right)));
        return operators;
    }
}
