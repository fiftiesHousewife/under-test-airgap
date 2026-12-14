package io.github.fiftieshousewife.airgap.localstart.explore.lending.searches;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.LocalDate;
import java.util.List;

// The class a search's body is read into: its date is one Jackson reads only as ISO writes it, whatever date pattern
// the body also holds; the entities its description gives as mandatory, which nothing reads
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class AdHocQuery {

    List<String> entities;
    String locale;
    String dateFormat;
    String loanDateOption;
    LocalDate loanFromDate;
}
