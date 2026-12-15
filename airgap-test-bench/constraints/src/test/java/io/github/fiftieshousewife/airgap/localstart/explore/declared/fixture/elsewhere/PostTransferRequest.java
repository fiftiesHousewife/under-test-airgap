package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.elsewhere;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

// A class of the same simple name as another request body, with other properties
@Getter
@SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "Only read as the class's bytecode, never run")
public class PostTransferRequest {

    @NotNull
    private String reference;
    private String channel;
}
