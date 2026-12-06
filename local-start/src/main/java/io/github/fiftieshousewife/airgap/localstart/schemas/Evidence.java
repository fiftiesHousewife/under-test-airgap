package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One piece of evidence of a column's type: the type it suggests, how strong it is (rank 1 the strongest, as in the
 * schema discovery plan), and what it was: a getter, a setter, a literal it was compared with, its name.
 */
public final class Evidence {

    static final int MAPPED = 3;
    static final int SQL_TYPE = 4;
    static final int SEEN = 5;
    static final int LOOSE = 6;
    static final int NAME = 7;

    private final int rank;
    private final String type;
    private final String what;

    Evidence(final int rank, final String type, final String what) {
        this.rank = rank;
        this.type = type;
        this.what = what;
    }

    /** @return how strong it is: 1 the strongest */
    public int getRank() {
        return rank;
    }

    /** @return the type it suggests, as written in the schema */
    public String getType() {
        return type;
    }

    // Its rank, type and what it was, for the evidence file
    Map<String, Object> described() {
        final Map<String, Object> described = new LinkedHashMap<>();
        described.put("rank", rank);
        described.put("type", type);
        described.put("what", what);
        return described;
    }

    /** @return what it was, for a person reading the schema */
    public String getWhat() {
        return what;
    }
}
