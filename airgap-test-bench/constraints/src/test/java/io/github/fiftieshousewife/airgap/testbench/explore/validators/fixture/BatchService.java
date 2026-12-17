package io.github.fiftieshousewife.airgap.testbench.explore.validators.fixture;

// A service that checks each item of a list in a loop, by the getter each item's value was read through
public final class BatchService {

    public void transfer(final TransferBatch batch) {
        for (final TransferRequest each : batch.getTransfers()) {
            Preconditions.checkArgument(each.getAmount() > 0, "the amount must be positive");
        }
    }
}
