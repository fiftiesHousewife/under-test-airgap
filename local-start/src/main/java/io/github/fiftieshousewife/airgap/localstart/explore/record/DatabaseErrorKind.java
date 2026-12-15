package io.github.fiftieshousewife.airgap.localstart.explore.record;

import java.util.Locale;

/**
 * The kinds of failure a database's error code shows (see DatabaseErrors): a value already in a unique column, a
 * foreign key's parent row missing, a child row still referring to a row, a null in a NOT NULL column, a CHECK
 * constraint failed, a text too long, a number out of range, a value of the wrong type, a date or time the database
 * can't read, a division by zero, and a value an enum column doesn't list.
 */
public enum DatabaseErrorKind {
    UNIQUE, PARENT_MISSING, CHILD_EXISTS, NOT_NULL, CHECK, TOO_LONG, OUT_OF_RANGE, CONVERSION, DATE_TIME,
    DIVISION_BY_ZERO, NOT_LISTED;

    static DatabaseErrorKind of(final String written) {
        return valueOf(written.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
