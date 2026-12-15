package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.stream.Stream;
import org.h2.api.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

// The table holds H2's own codes, as H2's ErrorCode lists them, each with the kind of failure it shows; another
// database's code, kept beside them, isn't read as H2's
class DatabaseErrorsTest {

    private static final int ORACLES_NOT_NULL = 1400;

    static Stream<Arguments> codes() {
        return Stream.of(
                Arguments.of(ErrorCode.DUPLICATE_KEY_1, DatabaseErrorKind.UNIQUE),
                Arguments.of(ErrorCode.REFERENTIAL_INTEGRITY_VIOLATED_PARENT_MISSING_1,
                        DatabaseErrorKind.PARENT_MISSING),
                Arguments.of(ErrorCode.REFERENTIAL_INTEGRITY_VIOLATED_CHILD_EXISTS_1, DatabaseErrorKind.CHILD_EXISTS),
                Arguments.of(ErrorCode.NULL_NOT_ALLOWED, DatabaseErrorKind.NOT_NULL),
                Arguments.of(ErrorCode.CHECK_CONSTRAINT_VIOLATED_1, DatabaseErrorKind.CHECK),
                Arguments.of(ErrorCode.VALUE_TOO_LONG_2, DatabaseErrorKind.TOO_LONG),
                Arguments.of(ErrorCode.NUMERIC_VALUE_OUT_OF_RANGE_1, DatabaseErrorKind.OUT_OF_RANGE),
                Arguments.of(ErrorCode.NUMERIC_VALUE_OUT_OF_RANGE_2, DatabaseErrorKind.OUT_OF_RANGE),
                Arguments.of(ErrorCode.DATA_CONVERSION_ERROR_1, DatabaseErrorKind.CONVERSION),
                Arguments.of(ErrorCode.INVALID_DATETIME_CONSTANT_2, DatabaseErrorKind.DATE_TIME),
                Arguments.of(ErrorCode.DIVISION_BY_ZERO_1, DatabaseErrorKind.DIVISION_BY_ZERO),
                Arguments.of(ErrorCode.ENUM_VALUE_NOT_PERMITTED, DatabaseErrorKind.NOT_LISTED));
    }

    @ParameterizedTest
    @MethodSource("codes")
    void readsEachOfH2sCodesAsTheKindOfFailureItShows(final int code, final DatabaseErrorKind kind) {
        assertThat(DatabaseErrors.kindOf(code)).hasValue(kind);
    }

    @Test
    void answersEachQuestionARanAsksFromTheTable() {
        final Ran clash = Ran.builder().sql("INSERT").failed(ErrorCode.DUPLICATE_KEY_1).build();
        final Ran ran = Ran.builder().sql("INSERT").build();
        assertAll(
                () -> assertThat(clash.isUniqueKeyBroken()).isTrue(),
                () -> assertThat(clash.isTooLong()).isFalse(),
                () -> assertThat(ran.errorKind()).isEmpty(),
                () -> assertThat(DatabaseErrors.kindOf(ErrorCode.SYNTAX_ERROR_2)).isEmpty(),
                () -> assertThat(DatabaseErrors.kindOf(ORACLES_NOT_NULL)).isEmpty());
    }
}
