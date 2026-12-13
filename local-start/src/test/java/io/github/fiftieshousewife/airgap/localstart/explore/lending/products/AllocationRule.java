package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

// The rules a working-capital product's payment allocation orders its payments by
enum AllocationRule {
    DUE_PENALTY,
    DUE_FEE,
    DUE_PRINCIPAL,
    IN_ADVANCE_PENALTY,
    IN_ADVANCE_FEE,
    IN_ADVANCE_PRINCIPAL
}
