package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.util.List;
import java.util.Set;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * What one try of a create showed: its status, the text of its response, the messages of the exceptions it met, the
 * lookups the SQL it caused made of the values it sent, the values it sent that broke a unique key or were out of their
 * column's range, and the table its INSERT made a row in, if it made one; the
 * exception it met; and each row a query it caused found, by each value bound.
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
    String madeIn;
    Fault fault;
    @Singular("read")
    List<Lookup> reads;
}
