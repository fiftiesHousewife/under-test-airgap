package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// A validator builder as a lending application writes one: the name and value of the parameter checked are held in
// the builder, and each check compares the value with its arguments, adding an error when it fails
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The validator adds each error to its caller's list")
public final class Checks {

    private final List<String> errors;
    private String parameterName;
    private Object checkedValue;
    private String itemField;
    private Integer itemIndex;
    private boolean ignoreNullValue;

    public Checks(final List<String> errors) {
        this.errors = errors;
    }

    public Checks reset() {
        this.parameterName = null;
        this.checkedValue = null;
        this.ignoreNullValue = false;
        return this;
    }

    public Checks parameter(final String name) {
        this.parameterName = name;
        return this;
    }

    public Checks parameterAtIndexArray(final String field, final Integer index) {
        this.itemField = field;
        this.itemIndex = index;
        return this;
    }

    public Checks value(final Object checked) {
        this.checkedValue = checked;
        return this;
    }

    public Checks ignoreIfNull() {
        this.ignoreNullValue = true;
        return this;
    }

    public Checks notNull() {
        if (this.checkedValue == null && !this.ignoreNullValue) {
            errors.add(parameterName + " is mandatory");
        }
        return this;
    }

    public Checks notExceedingLengthOf(final Integer maxLength) {
        if (this.checkedValue == null && this.ignoreNullValue) {
            return this;
        }
        if (this.checkedValue != null && this.checkedValue.toString().trim().length() > maxLength) {
            errors.add(parameterName + " exceeds max length of " + maxLength);
        }
        return this;
    }

    public Checks inMinMaxRange(final Integer min, final Integer max) {
        if (this.checkedValue != null) {
            final Integer number = Integer.valueOf(this.checkedValue.toString());
            if (number < min || number > max) {
                errors.add(parameterName + " must be between " + min + " and " + max);
            }
        }
        return this;
    }

    public Checks integerGreaterThanZero() {
        if (this.checkedValue != null) {
            final int number = Integer.parseInt(this.checkedValue.toString());
            if (number < 1) {
                errors.add(parameterName + " must be greater than 0");
            }
        }
        return this;
    }

    public Checks zeroOrPositiveAmount() {
        if (this.checkedValue != null && new BigDecimal(this.checkedValue.toString()).compareTo(BigDecimal.ZERO) < 0) {
            errors.add(parameterName + " " + itemField + " " + itemIndex + " must be zero or more");
        }
        return this;
    }

    public Checks isOneOfTheseValues(final Object... values) {
        if (this.checkedValue == null && this.ignoreNullValue) {
            return this;
        }
        final List<Object> allowed = Arrays.asList(values);
        if (this.checkedValue == null || !allowed.contains(this.checkedValue)) {
            errors.add(parameterName + " must be one of " + allowed);
        }
        return this;
    }
}
