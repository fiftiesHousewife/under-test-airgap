package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.MethodNode;

/**
 * The reference data in code each value a failure's frames passed is looked up among (see {@link CodeReferenceData}):
 * a method the frames passed through looks one of its parameters up in an enum's constants, and a caller outside it
 * reads the value it passes there by a name.
 */
public final class LookupsAlong {

    private final ClassFiles classes;
    private final PassedBy passedBy;

    /**
     * @param classes the application's class files
     * @param passedBy the name the callers read a value by that they pass a method at a parameter's place
     */
    public LookupsAlong(final ClassFiles classes, final PassedBy passedBy) {
        this.classes = classes;
        this.passedBy = passedBy;
    }

    /**
     * @param at the frame a failure was thrown at
     * @param callers the frames outside it, innermost first
     * @return the values each name is looked up among, by the name the callers read it by
     */
    public Map<String, List<String>> of(final ThrownAt at, final List<ThrownAt> callers) {
        final List<ThrownAt> frames = new ArrayList<>(callers);
        frames.add(0, at);
        final Map<String, List<String>> found = new LinkedHashMap<>();
        IntStream.range(0, frames.size()).forEach(place -> classes.methodsAt(frames.get(place)).forEach(each ->
                CodeReferenceData.byParameter(classes, each.getKey(), each.getValue()).forEach((parameter, values) ->
                        passedBy.name(frames.subList(place + 1, frames.size()), each.getValue(), parameter)
                                .ifPresent(name -> found.putIfAbsent(name, values)))));
        return found;
    }

    /** The name callers read a value by that they pass a method at a parameter's place from 0. */
    @FunctionalInterface
    public interface PassedBy {

        /**
         * @param callers the frames that may call the method, innermost first
         * @param called the method they may pass the value to
         * @param parameter the parameter's place
         * @return the name, if a caller reads the value it passes by one
         */
        Optional<String> name(List<ThrownAt> callers, MethodNode called, int parameter);
    }
}
