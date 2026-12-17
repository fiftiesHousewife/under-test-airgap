package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class TypedValidator {

    public enum AccountType {
        INDIVIDUAL(1, "individual"),
        GROUP(2, "group");

        private final Integer value;
        private final String name;

        AccountType(final Integer value, final String name) {
            this.value = value;
            this.name = name;
        }

        public static AccountType fromName(final String name) {
            for (final AccountType type : values()) {
                if (type.name.equals(name)) {
                    return type;
                }
            }
            return INDIVIDUAL;
        }

        public boolean isGroupAccount() {
            return this.value.equals(GROUP.value);
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // a required field under an enum's test is the shape read
    public void validate(final Map<String, Object> body) {
        final String typeName = (String) body.get("loanType");
        if (typeName != null && AccountType.fromName(typeName).isGroupAccount() && body.get("groupId") == null) {
            throw new IllegalArgumentException("groupId");
        }
        if (body.get("productId") == null) {
            throw new IllegalArgumentException("productId");
        }
    }
}
