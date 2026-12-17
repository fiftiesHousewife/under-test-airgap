package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.JoinRead;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * What one try of a create showed: its status, the text of its response, the messages of the exceptions it met, the
 * lookups the SQL it caused made of the values it sent, the values it sent that broke a unique key or were out of
 * their column's range, those longer than their column holds, with its size, the NOT NULL columns it bound a NULL to
 * and what the CHECK on a column allows by each value it bound there, the table its INSERT made a row in, if it made
 * one, and the table an INSERT reached, a failed one included (see MadeIn); the exception it met; each row a query it
 * caused found, by each value bound, and each reference by any value bound that found none; each read of a join
 * table by one of its keys, with what its rows held (see JoinRead); and the fields it lacked,
 * with their types: those the application's code read a null by at the line a NullPointerException it met was thrown
 * at (see NullKeys), and those a 400 holds the names of (see CreateRequests), with the example the API document gives
 * each of their names elsewhere, if it gives one; and, from the create's rules, the values the code takes for each
 * field and the limits on its value, by its path.
 */
@Value
@Builder(toBuilder = true)
public class TryOutcome {

    int status;
    String text;
    String thrown;
    @Singular
    List<Lookup> lookups;
    @Singular
    Set<String> clashes;
    @Singular
    Set<String> overflows;
    @Singular
    Set<String> nullColumns;
    @Singular
    List<Map.Entry<String, Declared>> columnConstraints;
    @Builder.Default
    Map<String, Integer> tooLong = Collections.emptyMap();
    String madeIn;
    String reached;
    Fault fault;
    @Singular("read")
    List<Lookup> reads;
    @Singular
    List<Lookup> misses;
    @Singular
    List<JoinRead> joinReads;
    @Builder.Default
    Map<String, String> missing = Collections.emptyMap();
    @Singular("requiredField")
    Set<String> required;
    @Singular("notTakenField")
    Set<String> notTaken;
    @Builder.Default
    Map<String, String> typed = Collections.emptyMap();
    @Builder.Default
    Map<String, String> documented = Collections.emptyMap();
    @Builder.Default
    Map<String, String> body = Collections.emptyMap();

    /**
     * @return the last lookup of a marker the try made if it ended in a server error, as an application that used what
     *     a lookup found unchecked fails; else null
     */
    public Lookup lastLookupBeforeServerError() {
        return status / 100 == 5 && !lookups.isEmpty() ? lookups.get(lookups.size() - 1) : null;
    }
}
