package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

// Each annotation by its type's descriptor (Ljakarta/persistence/Table;), with its values by name: a string, a whole
// number, or an enum constant's name.
final class AnnotationValues {

    private static final String CONSTANTS = "BCDFIJSZs";

    private final DataInputStream in;
    private final ConstantPool pool;

    AnnotationValues(final DataInputStream in, final ConstantPool pool) {
        this.in = in;
        this.pool = pool;
    }

    Map<String, Map<String, Object>> readAll() throws IOException {
        final Map<String, Map<String, Object>> all = new LinkedHashMap<>();
        for (int count = in.readUnsignedShort(); count > 0; count--) {
            final String type = pool.text(in.readUnsignedShort());
            all.put(type, readValues());
        }
        return all;
    }

    private Map<String, Object> readValues() throws IOException {
        final Map<String, Object> values = new LinkedHashMap<>();
        for (int count = in.readUnsignedShort(); count > 0; count--) {
            final String name = pool.text(in.readUnsignedShort());
            final Object value = readValue();
            if (value != null) {
                values.put(name, value);
            }
        }
        return values;
    }

    private Object readValue() throws IOException {
        final char tag = (char) in.readUnsignedByte();
        if (CONSTANTS.indexOf(tag) >= 0) {
            return pool.value(in.readUnsignedShort());
        }
        if (tag == 'e') {
            in.readUnsignedShort();
            return pool.text(in.readUnsignedShort());
        }
        return passOver(tag);
    }

    private Object passOver(final char tag) throws IOException {
        if (tag == '@') {
            in.readUnsignedShort();
            readValues();
        } else if (tag == '[') {
            for (int count = in.readUnsignedShort(); count > 0; count--) {
                readValue();
            }
        } else {
            in.readUnsignedShort();
        }
        return null;
    }
}
