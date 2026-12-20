package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

// The bytecode a handler starts with: its arguments passed to the hook, and the hook's body returned where it gives
// one, as Object r = SolveHook.enter(this, new Object[] {args...}, "owner name desc"); if (r != null) return (T) r;
final class HookCode {

    private static final Map<Integer, Class<?>> BOXES = boxesBySort();

    private HookCode() {
    }

    static void enter(final MethodVisitor mv, final String desc, final String id) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        arguments(mv, Type.getArgumentTypes(desc));
        mv.visitLdcInsn(id);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, Type.getInternalName(SolveHook.class), "enter",
                "(Ljava/lang/Object;[Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;", false);
        returnGiven(mv, desc);
    }

    private static void arguments(final MethodVisitor mv, final Type[] ps) {
        mv.visitLdcInsn(ps.length);
        mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
        int slot = 1;
        for (int i = 0; i < ps.length; i++) {
            mv.visitInsn(Opcodes.DUP);
            mv.visitLdcInsn(i);
            mv.visitVarInsn(ps[i].getOpcode(Opcodes.ILOAD), slot);
            box(mv, ps[i]);
            mv.visitInsn(Opcodes.AASTORE);
            slot += ps[i].getSize();
        }
    }

    private static void returnGiven(final MethodVisitor mv, final String desc) {
        mv.visitInsn(Opcodes.DUP);
        final Label run = new Label();
        mv.visitJumpInsn(Opcodes.IFNULL, run);
        mv.visitTypeInsn(Opcodes.CHECKCAST, Type.getReturnType(desc).getInternalName());
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitLabel(run);
        mv.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[] {"java/lang/Object"});
        mv.visitInsn(Opcodes.POP);
    }

    static void box(final MethodVisitor mv, final Type t) {
        final Class<?> boxed = BOXES.get(t.getSort());
        if (boxed == null) {
            return;
        }
        final Type type = Type.getType(boxed);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, type.getInternalName(), "valueOf",
                "(" + t.getDescriptor() + ")" + type.getDescriptor(), false);
    }

    private static Map<Integer, Class<?>> boxesBySort() {
        final Map<Integer, Class<?>> m = new HashMap<>();
        m.put(Type.INT, Integer.class);
        m.put(Type.LONG, Long.class);
        m.put(Type.BOOLEAN, Boolean.class);
        m.put(Type.DOUBLE, Double.class);
        m.put(Type.FLOAT, Float.class);
        m.put(Type.SHORT, Short.class);
        m.put(Type.BYTE, Byte.class);
        m.put(Type.CHAR, Character.class);
        return m;
    }
}
