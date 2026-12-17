package io.github.fiftieshousewife.airgap.agent.comparisons;

import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.implementation.Implementation;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.pool.TypePool;

/**
 * Rewrites each method of the application's own classes so it marks itself entered (see {@link Entered}) and each
 * comparison calls {@link Comparisons} first. A class's
 * static initializer is left as it is: it runs once, as the class loads, and what it compares is never a request's.
 */
public final class ComparisonProbes implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {

    @Override
    public MethodVisitor wrap(final TypeDescription instrumentedType, final MethodDescription instrumentedMethod,
            final MethodVisitor methodVisitor, final Implementation.Context implementationContext,
            final TypePool typePool, final int writerFlags, final int readerFlags) {
        if (instrumentedMethod.isTypeInitializer()) {
            return methodVisitor;
        }
        return new ProbedMethod(methodVisitor, instrumentedType.getName() + "." + instrumentedMethod.getInternalName(),
                instrumentedMethod.getDescriptor());
    }
}
