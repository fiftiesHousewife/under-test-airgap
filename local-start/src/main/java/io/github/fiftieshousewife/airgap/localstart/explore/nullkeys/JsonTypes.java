package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Type;

// The JSON type of a value the code reads: boolean, integer, number, object for a map, array for a collection or an
// array, else string
final class JsonTypes {

    private static final String[] BY_SORT = {"string", "boolean", "integer", "integer", "integer", "integer", "number",
        "integer", "number"};

    private static final String OBJECT = "object";
    private static final String ARRAY = "array";
    private static final Map<String, String> BOXED = boxedTypes();

    private JsonTypes() {
    }

    // A parameter's type: by its sort for a primitive, and for its boxed class, a map or a collection; string for any
    // other class
    static String of(final Type type) {
        if (type.getSort() == Type.ARRAY) {
            return ARRAY;
        }
        if (type.getSort() != Type.OBJECT) {
            return type.getSort() < BY_SORT.length ? BY_SORT[type.getSort()] : "string";
        }
        return BOXED.getOrDefault(type.getInternalName(), "string");
    }

    // The type of what a method returns
    static String returnedBy(final String descriptor) {
        return of(Type.getReturnType(descriptor));
    }

    private static Map<String, String> boxedTypes() {
        final Map<String, String> boxed = new HashMap<>();
        Arrays.asList("Integer", "Long", "Short", "Byte").forEach(name -> boxed.put("java/lang/" + name, "integer"));
        Arrays.asList("java/lang/Double", "java/lang/Float", "java/math/BigDecimal")
                .forEach(name -> boxed.put(name, "number"));
        boxed.put("java/lang/Boolean", "boolean");
        Arrays.asList("Map", "HashMap", "LinkedHashMap", "TreeMap", "SortedMap", "NavigableMap")
                .forEach(name -> boxed.put("java/util/" + name, OBJECT));
        Arrays.asList("List", "ArrayList", "LinkedList", "Set", "HashSet", "LinkedHashSet", "TreeSet", "SortedSet",
                "Collection").forEach(name -> boxed.put("java/util/" + name, ARRAY));
        return boxed;
    }
}
