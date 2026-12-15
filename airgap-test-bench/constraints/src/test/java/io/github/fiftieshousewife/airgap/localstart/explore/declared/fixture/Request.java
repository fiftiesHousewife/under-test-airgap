package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

// A request's base class, whose constraint its subclasses' bodies hold too
@Getter
public class Request {

    @NotNull
    private Long officeId;
}
