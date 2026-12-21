package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

// The local slot of a handler's parameter that holds the request's body: the one marked as the body, else the first
// object that no annotation binds to a part of the request other than its body
public final class BodySlots {

    private static final Pattern BINDS = Pattern.compile(".*/(QueryParam|PathParam|HeaderParam|CookieParam|FormParam"
            + "|MatrixParam|BeanParam|Context|RequestParam|PathVariable|RequestHeader|CookieValue|ModelAttribute);");

    private BodySlots() {
    }

    public static int of(final MethodNode m, final String desc) {
        final Type[] ps = Type.getArgumentTypes(desc);
        final int[] slots = CallTo.argumentSlots(desc, (m.access & Opcodes.ACC_STATIC) == 0);
        return IntStream.range(0, ps.length)
                .filter(i -> isBody(annotations(m, i), ps[i]))
                .map(i -> slots[i])
                .findFirst()
                .orElse(-1);
    }

    private static List<AnnotationNode> annotations(final MethodNode m, final int i) {
        return m.visibleParameterAnnotations == null || m.visibleParameterAnnotations[i] == null
                ? new ArrayList<>()
                : m.visibleParameterAnnotations[i];
    }

    private static boolean isBody(final List<AnnotationNode> as, final Type type) {
        if (as.stream().anyMatch(an -> an.desc.endsWith("/RequestBody;"))) {
            return true;
        }
        return type.getSort() == Type.OBJECT && as.stream().noneMatch(an -> BINDS.matcher(an.desc).matches());
    }
}
