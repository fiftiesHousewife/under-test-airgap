package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

public final class TermRequest {

    private Integer term;
    private boolean purchaseAllowed;

    public Integer getTerm() {
        return term;
    }

    public void setTerm(final Integer term) {
        this.term = term;
    }

    public boolean isPurchaseAllowed() {
        return purchaseAllowed;
    }

    public void setPurchaseAllowed(final boolean purchaseAllowed) {
        this.purchaseAllowed = purchaseAllowed;
    }
}
