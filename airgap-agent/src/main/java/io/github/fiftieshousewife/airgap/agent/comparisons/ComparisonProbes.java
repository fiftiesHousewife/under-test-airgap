package io.github.fiftieshousewife.airgap.agent.comparisons;

import net.bytebuddy.ClassFileVersion;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.implementation.Implementation;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.pool.TypePool;

/**
 * Rewrites each method of the application's own classes so it marks itself entered (see {@link Entered}), keeps its
 * place on the call chain (see {@link CallChain}), and each comparison calls {@link Comparisons} first. A class's
 * static initializer is left as it is: it runs once, as the class loads, and what it compares is never a request's. A
 * bridge method, which the compiler writes to call the method it stands for, is left as it is too, so the call that
 * led to that method is the one that called the bridge.
 */
public final class ComparisonProbes implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {

    @Override
    public MethodVisitor wrap(final TypeDescription instrumentedType, final MethodDescription instrumentedMethod,
            final MethodVisitor methodVisitor, final Implementation.Context implementationContext,
            final TypePool typePool, final int writerFlags, final int readerFlags) {
        if (instrumentedMethod.isTypeInitializer() || instrumentedMethod.isBridge()) {
            return methodVisitor;
        }
        final String method = instrumentedType.getName() + "." + instrumentedMethod.getInternalName();
        final ClassFileVersion version = instrumentedType.getClassFileVersion();
        final ChainedMethod.Kinds kinds = new ChainedMethod.Kinds(instrumentedMethod.isConstructor(),
                version == null || version.isAtLeast(ClassFileVersion.JAVA_V6));
        final MethodVisitor chained = new ChainedMethod(methodVisitor,
                new MethodCalls(method, instrumentedMethod.getDescriptor()), kinds);
        return new ProbedMethod(chained, method, instrumentedMethod.getDescriptor());
    }
}
