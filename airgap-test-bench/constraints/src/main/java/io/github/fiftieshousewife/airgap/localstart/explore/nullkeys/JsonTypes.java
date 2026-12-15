package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.types.JavaTypes;
import org.objectweb.asm.Type;

// The JSON type of a value the code reads, from the Java types table (see JavaTypes): boolean, integer, number,
// object for a map, array for a collection or an array, else string
final class JsonTypes {

    private static final String ARRAY = "array";

    private JsonTypes() {
    }

    // A parameter's type: array for an array, else the table's JSON type for the class or primitive, else string
    static String of(final Type type) {
        return type.getSort() == Type.ARRAY ? ARRAY : JavaTypes.jsonOf(type.getClassName()).orElse("string");
    }

    // The type of what a method returns
    static String returnedBy(final String descriptor) {
        return of(Type.getReturnType(descriptor));
    }
}
