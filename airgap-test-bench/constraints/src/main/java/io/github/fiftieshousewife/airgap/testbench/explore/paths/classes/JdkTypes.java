package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import org.objectweb.asm.Type;

/**
 * The superclass of a class of the JDK's own, such as an exception the application throws or catches, which the
 * application's class path doesn't hold; loaded by the bootstrap loader without being initialised.
 */
public final class JdkTypes {

    private JdkTypes() {
    }

    /**
     * @param type a class's internal name
     * @return its superclass's, if it is the JDK's own class; else null
     */
    public static String superclassOf(final String type) {
        if (!type.startsWith("java/")) {
            return null;
        }
        try {
            final Class<?> superclass = Class.forName(type.replace('/', '.'), false, null).getSuperclass();
            return superclass == null ? null : Type.getInternalName(superclass);
        } catch (ClassNotFoundException notInTheJdk) {
            return null;
        }
    }
}
