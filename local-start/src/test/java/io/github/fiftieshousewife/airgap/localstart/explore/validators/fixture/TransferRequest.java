package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

import lombok.Getter;

// A transfer's body, read through its getters
@Getter
public class TransferRequest {

    private int amount;
    private String reference;
}
