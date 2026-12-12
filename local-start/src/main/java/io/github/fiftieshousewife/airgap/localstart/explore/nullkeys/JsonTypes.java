package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import org.objectweb.asm.Type;

// The JSON type of what a method returns: boolean, integer, number or string
final class JsonTypes {

    private static final String[] BY_SORT = {"string", "boolean", "integer", "integer", "integer", "integer", "number",
        "integer", "number"};

    private JsonTypes() {
    }

    // By ASM's sort: void, boolean, char, byte, short, int, float, long, double, and string for any other
    static String returnedBy(final String descriptor) {
        final int sort = Type.getReturnType(descriptor).getSort();
        return sort < BY_SORT.length ? BY_SORT[sort] : "string";
    }
}
