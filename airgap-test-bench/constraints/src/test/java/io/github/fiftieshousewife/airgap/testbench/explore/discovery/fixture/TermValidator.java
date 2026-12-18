package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TermValidator {

    public void validate(final int type) {
        if (type < 1 || type > 4) {
            throw new IllegalArgumentException("type");
        }
    }

    public void named(final int type, final String name) {
        if (type > 0) {
            if (name == null) {
                throw new IllegalStateException("name");
            }
        }
    }

    public List<TermError> gathered(final Integer term) {
        final List<TermError> errors = new ArrayList<>();
        if (term == null) {
            errors.add(new TermError("term"));
        }
        return errors;
    }

    public void readFrom(final Map<String, Object> body) {
        final Object term = body.get("termFrequency");
        if (term == null) {
            throw new IllegalArgumentException("termFrequency");
        }
    }

    public void described(final Map<String, String> body) {
        if (!body.containsKey("locale")) {
            throw new IllegalArgumentException("locale");
        }
        if (body.get("name").length() > 100) {
            throw new IllegalArgumentException("name");
        }
    }

    public void coded(final Map<String, String> body) {
        if (body.get("code").length() < 3) {
            throw new IllegalArgumentException("code");
        }
        if (body.get("code").length() >= 50) {
            throw new IllegalArgumentException("code");
        }
    }

    public void byType(final Map<String, Integer> body) {
        if (body.get("rateType") == 2) {
            if (body.get("minRate") < 5) {
                throw new IllegalArgumentException("minRate");
            }
        }
    }

    public void flagged(final Map<String, Boolean> body) {
        if (!body.get("active")) {
            throw new IllegalArgumentException("active");
        }
    }

    public void requested(final TermRequest request) {
        if (request.getTerm() == null) {
            throw new IllegalArgumentException("term");
        }
    }

    public void exclusive(final Map<String, Object> body) {
        if (body.get("groupId") != null) {
            if (body.get("clientId") != null) {
                throw new IllegalArgumentException("clientId");
            }
        }
    }

    public void passedWith(final Map<String, Object> body) {
        if (body.get("repaymentEvery") != null) {
            if (body.get("locale") == null) {
                throw new IllegalArgumentException("locale");
            }
        }
    }

    public void knownKey(final Map<String, Object> body, final Set<Object> known) {
        if (body.get("key") == null || body.get("newPassword") == null) {
            return;
        }
        if (!known.contains(body.get("key"))) {
            throw new IllegalArgumentException("key");
        }
    }

    public void switched(final Map<String, Object> body, final int mode) {
        if (body.get("groupId") != null && body.get("clientId") != null) {
            switch (mode) {
                case 1 -> {
                    return;
                }
                default -> throw new IllegalArgumentException("mode");
            }
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // a check failing both ways under two guards is the shape read
    public void eitherWay(final Map<String, Object> body) {
        if (body.get("groupId") != null) {
            if (body.get("clientId") != null) {
                if ("X".equals(body.get("clientId"))) {
                    throw new IllegalArgumentException("x");
                }
                throw new IllegalStateException("other");
            }
        }
    }

    public void purchased(final TermRequest request, final Map<String, Object> body) {
        if (body.get("groupId") != null && request.isPurchaseAllowed()) {
            throw new IllegalArgumentException("purchase");
        }
    }
}
