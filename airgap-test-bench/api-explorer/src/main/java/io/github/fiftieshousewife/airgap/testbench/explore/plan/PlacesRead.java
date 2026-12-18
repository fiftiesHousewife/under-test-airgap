package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.nullkeys.EnumReads;
import io.github.fiftieshousewife.airgap.testbench.explore.referencedata.EnumConstants;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// A closed set the code holds by place: a value a method reads and takes the constant at that place among an enum's
// values() by, as Type.values()[request.getEntity()] does, is one of the places of the enum's constants, 0 up to one
// fewer than their number. The application may check nothing else, so a place past the end shows only as a 500
final class PlacesRead {

    private PlacesRead() {
    }

    // Where a rule a method holds was read, as class.method
    static String where(final Map.Entry<ClassNode, MethodNode> method) {
        return String.format(Locale.ROOT, "%s.%s", method.getKey().name.replace('/', '.'), method.getValue().name);
    }

    static Stream<Rule> of(final ClassFiles classes, final Map.Entry<ClassNode, MethodNode> method) {
        final String where = where(method);
        return EnumReads.byPlace(method.getKey().name, method.getValue()).entrySet().stream()
                .flatMap(read -> EnumConstants.places(classes, read.getValue())
                        .map(places -> Stream.of(Rule.builder()
                                .fieldPath(read.getKey())
                                .kind(RuleKind.ENUM)
                                .values(places)
                                .source(RuleSource.BYTECODE)
                                .readAt(where)
                                .build()))
                        .orElseGet(Stream::empty));
    }
}
