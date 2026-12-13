package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.elsewhere;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

// A class of the same simple name as another request body, with other properties
@Getter
public class PostTransferRequest {

    @NotNull
    private String reference;
    private String channel;
}
