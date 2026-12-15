package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

import java.util.Map;

// A request's data that checks its own fields with the builder a validator passes it, as it reads them
public final class CollateralData {

    private static final int REFERENCE_LENGTH = 20;

    private CollateralData() {
    }

    public static void validateAndParse(final Checks checks, final Map<String, Object> json) {
        checks.reset().parameter("collateralReference").value(json.get("collateralReference"))
                .notExceedingLengthOf(REFERENCE_LENGTH);
    }
}
