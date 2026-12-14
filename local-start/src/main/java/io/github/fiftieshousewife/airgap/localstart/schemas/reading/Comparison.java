package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

/**
 * A column a statement's placeholder is compared with or written to ({@code status = ?}, {@code SET total = ?}, a
 * value of an INSERT with its columns listed), and how: {@code =}, {@code like}, {@code in} and the like.
 */
public final class Comparison {

    private final Reference column;
    private final int placeholder;
    private final String how;

    Comparison(final Reference column, final int placeholder, final String how) {
        this.column = column;
        this.placeholder = placeholder;
        this.how = how;
    }

    /** @return the column */
    public Reference getColumn() {
        return column;
    }

    /** @return which of the statement's placeholders it is, from 0, in the order the shape has them */
    public int getPlaceholder() {
        return placeholder;
    }

    /**
     * @return how: an operator, {@code like}, {@code in}, {@code between}, any of those three with {@code not } before
     *     it, or {@code value} for one written
     */
    public String getHow() {
        return how;
    }

    /** @return whether the comparison converts what it is given, as LIKE does, so says little of the column's type */
    public boolean isLoose() {
        return how.endsWith("like");
    }
}
