package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

// A service that checks its request with preconditions that carry no field's name: each field is known only by the
// getter its value was read through
public final class TransferService {

    private static final int LONGEST_REFERENCE = 20;

    public void transfer(final TransferRequest request) {
        Preconditions.checkArgument(request.getAmount() > 0, "the amount must be positive");
        Preconditions.checkArgument(request.getReference().length() <= LONGEST_REFERENCE, "the reference is too long");
    }
}
