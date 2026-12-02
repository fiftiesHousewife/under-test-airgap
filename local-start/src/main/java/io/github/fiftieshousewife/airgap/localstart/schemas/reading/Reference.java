package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

/** A column a statement names, with the table or alias it was named with, if any ({@code o.status}). */
public final class Reference {

    private final String qualifier;
    private final String column;

    /**
     * @param qualifier the table or alias it was named with, or null
     * @param column its name
     */
    public Reference(final String qualifier, final String column) {
        this.qualifier = qualifier;
        this.column = column;
    }

    /** @return the table or alias the column was named with, or null */
    public String getQualifier() {
        return qualifier;
    }

    /** @return the column's name */
    public String getColumn() {
        return column;
    }
}
