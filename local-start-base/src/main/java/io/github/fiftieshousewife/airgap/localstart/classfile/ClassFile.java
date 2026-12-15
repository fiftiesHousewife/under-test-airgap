package io.github.fiftieshousewife.airgap.localstart.classfile;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A class file read from its bytes, as the Java Virtual Machine Specification lays one out (chapter 4), without loading
 * the class, so none of its code runs: its name, its superclass, its access flags, its fields and its annotations.
 * Annotation values nested in arrays or other annotations are passed over: JPA's mapping needs only the strings,
 * numbers and enum constants at the top.
 */
public final class ClassFile {

    private static final int MAGIC = 0xCAFEBABE;
    private static final String ANNOTATIONS = "RuntimeVisibleAnnotations";
    private static final int ENUM = 0x4000;

    private final DataInputStream in;
    private final ConstantPool pool;
    private int access;
    private String name;
    private String superName;
    private Map<String, Map<String, Object>> annotations = Collections.emptyMap();
    private final List<JavaField> fields = new ArrayList<>();

    private ClassFile(final byte[] bytes) throws IOException {
        this.in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readInt() != MAGIC) {
            throw new IOException("not a class file");
        }
        in.readInt();
        this.pool = ConstantPool.read(in);
    }

    /**
     * @param bytes a class file's bytes
     * @return the class file they hold
     * @throws IOException if they don't hold a whole class file
     */
    public static ClassFile of(final byte[] bytes) throws IOException {
        final ClassFile file = new ClassFile(bytes);
        file.readBody();
        return file;
    }

    private void readBody() throws IOException {
        access = in.readUnsignedShort();
        name = pool.className(in.readUnsignedShort());
        superName = pool.className(in.readUnsignedShort());
        in.readFully(new byte[2 * in.readUnsignedShort()]);
        for (int count = in.readUnsignedShort(); count > 0; count--) {
            final int access = in.readUnsignedShort();
            final String fieldName = pool.text(in.readUnsignedShort());
            final String descriptor = pool.text(in.readUnsignedShort());
            fields.add(new JavaField(fieldName, descriptor, access, readAttributes()));
        }
        for (int count = in.readUnsignedShort(); count > 0; count--) {
            in.readFully(new byte[6]);
            readAttributes();
        }
        annotations = readAttributes();
    }

    private Map<String, Map<String, Object>> readAttributes() throws IOException {
        Map<String, Map<String, Object>> found = Collections.emptyMap();
        for (int count = in.readUnsignedShort(); count > 0; count--) {
            final String attribute = pool.text(in.readUnsignedShort());
            final int length = in.readInt();
            if (ANNOTATIONS.equals(attribute)) {
                found = new AnnotationValues(in, pool).readAll();
            } else {
                in.readFully(new byte[length]);
            }
        }
        return found;
    }

    /** @return its name as the class file writes it, {@code a/b/Outer$Inner} */
    public String getName() {
        return name;
    }

    /** @return its superclass's name, as {@link #getName} writes it */
    public String getSuperName() {
        return superName;
    }

    /** @return the values of each annotation on the class, by its type's descriptor */
    public Map<String, Map<String, Object>> getAnnotations() {
        return Collections.unmodifiableMap(annotations);
    }

    /** @return its fields, in the order declared */
    public List<JavaField> getFields() {
        return Collections.unmodifiableList(fields);
    }

    /** @return whether the class is an enum */
    public boolean isEnum() {
        return (access & ENUM) != 0;
    }
}
