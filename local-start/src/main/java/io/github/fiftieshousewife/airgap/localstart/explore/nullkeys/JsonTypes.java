package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Type;

// The JSON type of what a method returns: boolean, integer, number or string
final class JsonTypes {

    private static final String[] BY_SORT = {"string", "boolean", "integer", "integer", "integer", "integer", "number",
        "integer", "number"};

    private static final Map<String, String> BOXED = boxedTypes();

    private JsonTypes() {
    }

    // A parameter's type: by its sort for a primitive, and for its boxed class; string for any other class
    static String of(final Type type) {
        if (type.getSort() != Type.OBJECT) {
            return type.getSort() < BY_SORT.length ? BY_SORT[type.getSort()] : "string";
        }
        return BOXED.getOrDefault(type.getInternalName(), "string");
    }

    // By ASM's sort: void, boolean, char, byte, short, int, float, long, double, and string for any other
    static String returnedBy(final String descriptor) {
        final int sort = Type.getReturnType(descriptor).getSort();
        return sort < BY_SORT.length ? BY_SORT[sort] : "string";
    }

    private static Map<String, String> boxedTypes() {
        final Map<String, String> boxed = new HashMap<>();
        Arrays.asList("Integer", "Long", "Short", "Byte").forEach(name -> boxed.put("java/lang/" + name, "integer"));
        Arrays.asList("java/lang/Double", "java/lang/Float", "java/math/BigDecimal")
                .forEach(name -> boxed.put(name, "number"));
        boxed.put("java/lang/Boolean", "boolean");
        return boxed;
    }
}
