package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import java.io.DataInputStream;
import java.io.IOException;

// The class file's constant pool: its text, its whole numbers, and the classes it names; other entries are skipped by
// their size, a long or a double taking two places.
final class ConstantPool {

    private static final int UTF8 = 1;
    private static final int INTEGER = 3;
    private static final int LONG = 5;
    private static final int DOUBLE = 6;
    private static final int CLASS = 7;
    private static final int[] SIZES = {0, 0, 0, 4, 4, 8, 8, 2, 2, 4, 4, 4, 4, 0, 0, 3, 2, 4, 4, 2, 2};

    private final Object[] entries;

    private ConstantPool(final int count) {
        this.entries = new Object[count];
    }

    static ConstantPool read(final DataInputStream in) throws IOException {
        final ConstantPool pool = new ConstantPool(in.readUnsignedShort());
        for (int at = 1; at < pool.entries.length; at++) {
            at += pool.readEntry(in, at, in.readUnsignedByte());
        }
        return pool;
    }

    // How many places past this one the entry also takes
    private int readEntry(final DataInputStream in, final int at, final int tag) throws IOException {
        entries[at] = entry(in, tag);
        return tag == LONG || tag == DOUBLE ? 1 : 0;
    }

    // The entry's value if the pool keeps it, or else null, once its bytes are skipped
    private static Object entry(final DataInputStream in, final int tag) throws IOException {
        if (tag == UTF8) {
            return in.readUTF();
        }
        if (tag == INTEGER) {
            return in.readInt();
        }
        if (tag == CLASS) {
            return new int[] {in.readUnsignedShort()};
        }
        in.readFully(new byte[SIZES[tag]]);
        return null;
    }

    String text(final int at) {
        return entries[at] instanceof String ? (String) entries[at] : null;
    }

    Object value(final int at) {
        return entries[at];
    }

    String className(final int at) {
        return at == 0 || !(entries[at] instanceof int[]) ? null : text(((int[]) entries[at])[0]);
    }
}
