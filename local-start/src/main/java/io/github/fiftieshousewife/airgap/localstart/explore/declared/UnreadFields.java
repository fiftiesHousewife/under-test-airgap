package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The fields of a body's class that nothing reads: no class in the package above the class's, other than the class
// itself, reads the field or calls its getter, as an application whose body's classes sit beside its services reads
// them there
final class UnreadFields {

    private static final Pattern GETTER = Pattern.compile("(?:get|is)([A-Z])(\\w*)");
    private final ClassPathFiles files;
    private final ClassFiles classes;

    UnreadFields(final ClassPathFiles files, final ClassFiles classes) {
        this.files = files;
        this.classes = classes;
    }

    // The names given that the body's class holds as fields and nothing reads
    List<String> of(final ClassNode body, final List<String> names) {
        final Set<String> held = body.fields.stream().map(field -> field.name).collect(Collectors.toSet());
        final Set<String> read = readsOf(body.name);
        return names.stream().filter(held::contains).filter(name -> !read.contains(name)).distinct()
                .collect(Collectors.toList());
    }

    private Set<String> readsOf(final String owner) {
        final Set<String> read = new HashSet<>();
        files.classesUnder(above(owner)).stream().map(classes::node).filter(Optional::isPresent).map(Optional::get)
                .filter(node -> !node.name.equals(owner)).forEach(node -> node.methods.forEach(method -> method
                        .instructions.forEach(each -> readOf(each, owner).ifPresent(read::add))));
        return read;
    }

    // The field an instruction reads of the owner's: by its own name, or by a getter's, as get or is and the name
    private static Optional<String> readOf(final AbstractInsnNode instruction, final String owner) {
        if (instruction instanceof FieldInsnNode && instruction.getOpcode() == Opcodes.GETFIELD) {
            final FieldInsnNode field = (FieldInsnNode) instruction;
            return field.owner.equals(owner) ? Optional.of(field.name) : Optional.empty();
        }
        if (instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).owner.equals(owner)) {
            return fieldOfGetter(((MethodInsnNode) instruction).name);
        }
        return Optional.empty();
    }

    private static Optional<String> fieldOfGetter(final String method) {
        final Matcher getter = GETTER.matcher(method);
        return getter.matches() ? Optional.of(String.format(Locale.ROOT, "%s%s",
                getter.group(1).toLowerCase(Locale.ROOT), getter.group(2))) : Optional.empty();
    }

    // The package above the class's: org/example/search for org/example/search/data/Query
    private static String above(final String internalName) {
        final String place = internalName.substring(0, Math.max(0, internalName.lastIndexOf('/')));
        return place.substring(0, Math.max(0, place.lastIndexOf('/')));
    }
}
