package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.AbstractMap.SimpleEntry;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Reads, from the application's class files without loading them, the names of a request's values that a frame's line
 * used: each value the line calls a method on is followed back to the calls that made it, through the locals it was
 * kept in, and the text each call was passed is its name, a nested one a path, as
 * {@code json.getAsJsonObject("terms").getAsJsonPrimitive("rate")} gives terms.rate. A NullPointerException thrown at
 * the line means the request left out one of these.
 */
public final class NullKeys {

    private static final int MOST_FRAMES = 12;
    private static final int CALLS_DEEP = 3;
    private static final List<String> STRUCTURED = Arrays.asList("array", "object");

    private final ClassFiles classFiles;

    /** @param classFiles the application's class files */
    public NullKeys(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    /**
     * @param thrownAt the frame the exception was thrown at
     * @param message the exception's message, which may name the local that was null
     * @return each name, longest path first, with the JSON type of what the call made on its value returns: boolean,
     *     integer, number or string; none if the frame's class or method isn't found. Only the names of the local the
     *     message names, if it names one. The name of an object another value at the line was read from is left out,
     *     as it is no field of its own
     */
    public Map<String, String> at(final ThrownAt thrownAt, final String message) {
        final Map<String, String> keys = new TreeMap<>(Comparator.comparingInt(NullKeys::depth).reversed()
                .thenComparing(Comparator.naturalOrder()));
        methods(thrownAt).forEach(method -> new ValueSources(method.getKey(), method.getValue(),
                new Called(classFiles, 0)).keysAt(thrownAt.getLine(), Instructions.nulled(method.getValue(), message))
                .forEach(keys::putIfAbsent));
        keys.keySet().removeIf(key -> keys.keySet().stream().anyMatch(other -> other.startsWith(key + ".")));
        return keys;
    }

    /**
     * @param frames the frames of the exception, the one it was thrown at first, as the agent keeps them
     * @param message the exception's message
     * @return the names, as {@link #at} gives them, of the first frame in the application's own classes that reads one,
     *     following a value its method was passed to where the caller passed it, or to the annotation that names it in
     *     a request; none if no frame reads one, or if the message names a local the method set itself, as a value it
     *     looked up, which no frame further down was passed
     */
    public Map<String, String> along(final List<ThrownAt> frames, final String message) {
        if (frames.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<String, String> thrown = at(frames.get(0), message);
        return thrown.isEmpty() && !setItself(frames.get(0), message) ? new FrameWalk(classFiles).along(frames)
                : thrown;
    }

    /**
     * @param frames the frames of an exception thrown while a value was read, the one it was thrown at first
     * @return the name the read was made by, with the JSON type the read returns, where that is a list or an object:
     *     the text passed to the call of the frame below's method, at the first of the application's frames up from it
     *     whose call is passed one, as {@code extractArrayNamed("loans", element)} is when the JSON library's
     *     {@code getAsJsonArray} throws on text; none if no frame's call is
     */
    public Map<String, String> readAs(final List<ThrownAt> frames) {
        for (int at = 1; at < Math.min(frames.size(), MOST_FRAMES); at++) {
            final String below = frames.get(at - 1).getMethod();
            final ThrownAt frame = frames.get(at);
            final Optional<Map.Entry<String, String>> read = Methods.at(classFiles, frame).flatMap(sources ->
                    readBy(sources, frame.getLine(), below));
            if (read.isPresent()) {
                return STRUCTURED.contains(read.get().getValue()) ? Collections.singletonMap(read.get().getKey(),
                        read.get().getValue()) : Collections.emptyMap();
            }
        }
        return Collections.emptyMap();
    }

    // The name a call on the line to the method was made by, from the value it made, with the type it returns
    private static Optional<Map.Entry<String, String>> readBy(final ValueSources sources, final int line,
            final String method) {
        return Instructions.onLine(sources.node(), line).stream().filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast).filter(call -> call.name.equals(method) && call.getNext() != null)
                .map(call -> new SimpleEntry<>(made(sources, call), JsonTypes.returnedBy(call.desc)))
                .filter(read -> !read.getKey().isEmpty()).<Map.Entry<String, String>>map(read -> read).findFirst();
    }

    // The names the value the call made was read by: the value on top of the stack once it has run
    private static String made(final ValueSources sources, final MethodInsnNode call) {
        final Frame<SourceValue> after = sources.frameOf(call.getNext());
        return after == null || after.getStackSize() == 0 ? "" : sources.pathOf(Instructions.top(after));
    }

    /**
     * @param frame a frame of the application's code
     * @param text a text an exception's message is
     * @return whether the frame's line was read and neither it nor the lines feeding it hold the text, as a constant
     *     or in a method they call, as a line passing a JDK method a value it checks by its own parameter's name
     *     doesn't; false if the frame's class or method isn't found
     */
    public boolean lacksConstant(final ThrownAt frame, final String text) {
        final List<MethodNode> found = methods(frame).map(Map.Entry::getValue).collect(Collectors.toList());
        return !found.isEmpty() && found.stream().noneMatch(method -> Instructions.feeding(method, frame.getLine())
                .stream().anyMatch(each -> holds(each, text)));
    }

    // The text as a constant, or a call whose method holds it within CALLS_DEEP calls, as a helper reading a field does
    private boolean holds(final AbstractInsnNode each, final String text) {
        return each instanceof LdcInsnNode && text.equals(((LdcInsnNode) each).cst)
                || each instanceof MethodInsnNode && classFiles.holdsText((MethodInsnNode) each, text, CALLS_DEEP);
    }

    // Whether the message names a local of the frame's method that isn't one of its parameters
    private boolean setItself(final ThrownAt thrownAt, final String message) {
        return methods(thrownAt).anyMatch(method -> Instructions.slotNamed(method.getValue(), message)
                .filter(slot -> Instructions.parameterAt(method.getValue(), slot) < 0).isPresent());
    }

    private Stream<Map.Entry<String, MethodNode>> methods(final ThrownAt thrownAt) {
        return classFiles.named(thrownAt.getClassName().replace('.', '/')).map(node -> node.methods.stream()
                .filter(method -> method.name.equals(thrownAt.getMethod()))
                .map(method -> (Map.Entry<String, MethodNode>) new SimpleEntry<>(node.name, method)))
                .orElseGet(Stream::empty);
    }

    private static int depth(final String path) {
        return path.split("\\.").length;
    }
}
