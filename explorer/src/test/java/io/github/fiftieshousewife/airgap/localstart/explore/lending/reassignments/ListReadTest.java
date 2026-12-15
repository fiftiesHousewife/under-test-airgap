package io.github.fiftieshousewife.airgap.localstart.explore.lending.reassignments;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.FaultNullKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The fault a body sending a list as text meets, thrown by the JSON library's read of the list and naming only the
// value: the walk down its frames reaches the name the create's code passed the helper, read as a list
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
class ListReadTest {

    @Test
    void namesTheFieldTheCodeReadsAsAList() throws URISyntaxException {
        final Fault fault = faultOf(thrownBy(Map.of("loans", "agohv6")));

        assertThat(new FaultNullKeys(Collections.singletonList(classes())).apply(fault))
                .containsExactly(Map.entry("loans", "array"));
    }

    // A rule the application throws, from a method passed the currency that returns a list, reads no field as a list
    @Test
    void readsNoListFromARuleTheApplicationThrowsItself() throws URISyntaxException {
        final Fault fault = faultOf(ruleBroken(Map.of("currencyCode", "EUR", "charges", List.of(Map.of("id", 1)))));

        assertThat(new FaultNullKeys(Collections.singletonList(classes())).apply(fault)).isEmpty();
    }

    private static RuntimeException ruleBroken(final Map<?, ?> body) {
        try {
            ProductCharges.create(body);
        } catch (ProductCharges.CurrencyMismatch expected) {
            return expected;
        }
        throw new IllegalStateException("The rule didn't throw");
    }

    private static Fault faultOf(final RuntimeException thrown) {
        final List<String> frames = Arrays.stream(thrown.getStackTrace()).limit(4)
                .map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
                .collect(Collectors.toList());
        return new Fault(thrown.getMessage(), thrown.getClass().getName(), frames.get(0)).withFrames(frames);
    }

    private static IllegalStateException thrownBy(final Map<?, ?> body) {
        try {
            new LoanReassignments(null, null).create(body);
        } catch (IllegalStateException expected) {
            return expected;
        } catch (IOException unexpected) {
            throw new IllegalStateException(unexpected);
        }
        throw new IllegalStateException("The read of the list didn't throw");
    }

    private static File classes() throws URISyntaxException {
        return new File(ListReadTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
