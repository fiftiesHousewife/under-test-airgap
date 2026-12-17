package io.github.fiftieshousewife.airgap.testbench.explore.validators.fixture;

import java.util.List;

public final class TransferBatch {

    private final List<TransferRequest> transfers;

    public TransferBatch(final List<TransferRequest> transfers) {
        this.transfers = List.copyOf(transfers);
    }

    public List<TransferRequest> getTransfers() {
        return transfers;
    }
}
