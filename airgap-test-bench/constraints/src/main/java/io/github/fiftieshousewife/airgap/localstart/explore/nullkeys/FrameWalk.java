package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.SourceValue;

// The names a null value was read by, followed down an exception's frames (see NullKeys#along): a frame whose class
// isn't the application's, such as the JDK's Enum.valueOf, is passed over, and the next frame's call of it read; a
// value the frame's method was passed is read where its caller passed it, or from the annotation that names it in a
// request, for a method the framework calls
final class FrameWalk {

    private static final int MOST_FRAMES = 12;

    private final ClassFiles classFiles;
    private Callee callee;
    private final List<Ending> walked = new ArrayList<>();

    FrameWalk(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    Map<String, String> along(final List<ThrownAt> frames) {
        callee = null;
        walked.clear();
        return frames.subList(0, Math.min(frames.size(), MOST_FRAMES)).stream().map(this::step)
                .filter(Optional::isPresent).map(Optional::get).findFirst().orElse(Collections.emptyMap());
    }

    // A frame not in the application's classes is passed over, the first such naming the method its caller called
    private Optional<Map<String, String>> step(final ThrownAt frame) {
        final Optional<ValueSources> sources = Methods.at(classFiles, frame);
        if (!sources.isPresent()) {
            callee = callee == null ? Callee.unread(frame.getMethod()) : callee;
            return Optional.empty();
        }
        return keysAt(sources.get(), frame);
    }

    // The keys the frame reads, if it ends the walk: empty, to go on to the caller with the parameter it was passed
    private Optional<Map<String, String>> keysAt(final ValueSources sources, final ThrownAt frame) {
        final List<Argument> passed = callee == null ? Collections.emptyList()
                : Calls.to(sources, frame.getLine(), callee);
        final Map<String, String> keys = callee == null ? sources.keysAt(frame.getLine(), ignored -> true)
                : named(sources, passed);
        final List<Integer> parameters = parametersOf(sources, frame, passed);
        walked.add(new Ending(sources, nullValues(sources, frame, passed)));
        if (!keys.isEmpty() || parameters.isEmpty()) {
            return Optional.of(keys);
        }
        callee = new Callee(frame.getMethod(), parameters);
        return parameters.stream().map(parameter -> bound(sources.node(), parameter)).filter(Optional::isPresent)
                .map(Optional::get).findFirst();
    }

    // The name a framework binds the parameter by, with its JSON type
    private static Optional<Map<String, String>> bound(final MethodNode method, final int parameter) {
        final String type = JsonTypes.of(Type.getArgumentTypes(method.desc)[parameter]);
        return ParameterNames.of(method, parameter).map(name -> Collections.singletonMap(name, type));
    }

    // The parameters of the frame's method the null value may have come in by: those a call on the line was made on,
    // at the frame thrown at, else those it passed a call; further up, those the line passed the method below
    private List<Integer> parametersOf(final ValueSources sources, final ThrownAt frame,
            final List<Argument> passed) {
        if (callee == null) {
            final List<Integer> receivers = Parameters.receiverParameters(sources, frame.getLine());
            return receivers.isEmpty() ? Parameters.passedParameters(sources, frame.getLine()) : receivers;
        }
        return passed.stream().map(each -> Parameters.of(sources, each.getValue())).filter(Optional::isPresent)
                .map(Optional::get).distinct().collect(Collectors.toList());
    }

    // Each of the application's frames the walk read, in order, with the values that may have been null there
    List<Ending> visited() {
        return Collections.unmodifiableList(walked);
    }

    private List<SourceValue> nullValues(final ValueSources sources, final ThrownAt frame,
            final List<Argument> passed) {
        return callee == null ? Instructions.onLine(sources.node(), frame.getLine()).stream().map(sources::receiver)
                .filter(Optional::isPresent).map(Optional::get).collect(Collectors.toList())
                : passed.stream().map(Argument::getValue).collect(Collectors.toList());
    }

    private static Map<String, String> named(final ValueSources sources, final List<Argument> passed) {
        final Map<String, String> keys = new LinkedHashMap<>();
        passed.forEach(each -> Optional.of(sources.pathOf(each.getValue())).filter(path -> !path.isEmpty())
                .ifPresent(path -> keys.putIfAbsent(path, JsonTypes.of(each.getType()))));
        return keys;
    }
}
