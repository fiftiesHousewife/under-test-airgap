package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import org.junit.jupiter.api.Test;

class ComparisonProbesTest {

    private static final TypeDescription PRODUCT = TypeDescription.ForLoadedType.of(Product.class);

    @Test
    void leavesAStaticInitializerAsItIs() {
        final MethodVisitor written = new MethodVisitor(Opcodes.ASM9) {
        };

        assertThat(new ComparisonProbes().wrap(PRODUCT, new MethodDescription.Latent.TypeInitializer(PRODUCT),
                written, null, null, 0, 0)).isSameAs(written);
    }

    @Test
    void probesAnyOtherMethod() throws NoSuchMethodException {
        final MethodVisitor written = new MethodVisitor(Opcodes.ASM9) {
        };
        final MethodDescription failures = new MethodDescription.ForLoadedMethod(
                Product.class.getMethod("failures", String.class, int.class));

        assertThat(new ComparisonProbes().wrap(PRODUCT, failures, written, null, null, 0, 0))
                .isInstanceOf(ProbedMethod.class);
    }
}
