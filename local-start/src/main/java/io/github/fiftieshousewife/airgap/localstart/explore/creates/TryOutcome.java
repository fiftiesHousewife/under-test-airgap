package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.List;
import java.util.Set;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * What one try of a create showed: its status, the text of its response, the messages of the exceptions it met, the
 * lookups the SQL it caused made of the values it sent, and the table its INSERT made a row in, if it made one.
 */
@Value
@Builder
public class TryOutcome {

    int status;
    String text;
    String thrown;
    @Singular
    List<Lookup> lookups;
    @Singular
    Set<String> clashes;
    String madeIn;
}
