package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.search;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;

// The class the search's body is read into: Jackson reads a date with no @JsonFormat only as ISO writes it
@SuppressFBWarnings(value = {"UUF_UNUSED_FIELD", "UWF_UNWRITTEN_FIELD"}, justification = "Read only as a class file")
public class AdHocSearch {

    String entities;
    String channel;
    LocalDate loanFromDate;
    @JsonFormat(pattern = "dd MMMM yyyy")
    LocalDate loanToDate;

    public String getChannel() {
        return channel;
    }
}
