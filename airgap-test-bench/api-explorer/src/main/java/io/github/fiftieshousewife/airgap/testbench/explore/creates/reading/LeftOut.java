package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

// The fields sent that a create's model holds the application doesn't take, each judged on the body without those
// before it, so of two fields that can't go together only one is left out. A field left out then goes back in where,
// beside the fields kept, every field is taken: in a chain, a left out while b is sent and b while c is, leaving out b
// frees a
final class LeftOut {

    private final CreateRequestRules model;
    private final Map<String, String> body;
    private final Map<String, String> left;

    private LeftOut(final CreateRequestRules model, final Map<String, String> body) {
        this.model = model;
        this.body = body;
        this.left = new LinkedHashMap<>(body);
    }

    static Set<String> of(final CreateRequestRules model, final Map<String, String> body) {
        return new LeftOut(model, body).leftOut();
    }

    private Set<String> leftOut() {
        final Set<String> notTaken = new LinkedHashSet<>();
        body.keySet().stream()
                .filter(path -> isNotTaken(path, left))
                .forEach(path -> {
                    notTaken.add(path);
                    left.remove(path);
                });
        notTaken.removeIf(this::restored);
        return notTaken;
    }

    private boolean isNotTaken(final String path, final Map<String, String> chosen) {
        return model.effectiveRule(FieldPath.of(path), RuleKind.NOT_TAKEN, RequestValues.of(chosen)).isPresent();
    }

    private boolean restored(final String path) {
        final Map<String, String> with = new LinkedHashMap<>(left);
        with.put(path, body.get(path));
        final boolean taken = with.keySet().stream()
                .noneMatch(field -> isNotTaken(field, with));
        if (taken) {
            left.put(path, body.get(path));
        }
        return taken;
    }
}
