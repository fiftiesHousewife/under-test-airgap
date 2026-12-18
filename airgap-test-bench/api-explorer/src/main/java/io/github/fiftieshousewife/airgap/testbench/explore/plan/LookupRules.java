package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.discovery.EntityLookups;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.Map;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The table a field's value refers to: a method that looks a row up by the field, through a repository of an entity
// kept in a table (see EntityLookups), refers it to that table's key column
final class LookupRules {

    private LookupRules() {
    }

    static Stream<Rule> of(final EntityLookups lookups, final Map.Entry<ClassNode, MethodNode> method) {
        final String where = PlacesRead.where(method);
        return lookups.of(method.getKey().name, method.getValue()).entrySet().stream()
                .map(field -> Rule.builder()
                        .path(field.getKey())
                        .kind(Kinds.REFERENCES)
                        .value(field.getValue())
                        .evidence(Evidence.BYTECODE)
                        .where(where)
                        .build());
    }
}
