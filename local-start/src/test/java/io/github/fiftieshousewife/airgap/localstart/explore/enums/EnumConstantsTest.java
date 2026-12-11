package io.github.fiftieshousewife.airgap.localstart.explore.enums;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// An enum's constants read from its class file, found on the class path by its canonical name, as the JDK's message
// names it: the constants in the order declared, one with a body of its own included, and no other static field
class EnumConstantsTest {

    private static final String HERE = "io.github.fiftieshousewife.airgap.localstart.explore.enums.EnumConstantsTest";

    @SuppressWarnings("unused")
    enum EntityType {
        CLIENTS,
        GROUPS {
            @Override
            String plural() {
                return "groups";
            }
        },
        LOANS;

        static final EntityType FIRST = CLIENTS;
        private final int order = ordinal();

        String plural() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    @Test
    void readsAnEnumsConstantsInTheOrderDeclared() {
        assertThat(EnumConstants.named(HERE + ".EntityType", EnumConstantsTest::classFile))
                .containsExactly("CLIENTS", "GROUPS", "LOANS");
    }

    @Test
    void readsNoneForAClassThatIsntAnEnumIsntThereOrIsCutShort() {
        assertAll(
                () -> assertThat(EnumConstants.named(HERE, EnumConstantsTest::classFile)).isEmpty(),
                () -> assertThat(EnumConstants.named(HERE + ".Missing", EnumConstantsTest::classFile)).isEmpty(),
                () -> assertThat(EnumConstants.named("Kind", EnumConstantsTest::classFile)).isEmpty(),
                () -> assertThat(EnumConstants.named("a.Kind", ignoredPath -> Optional.of(new byte[] {(byte) 0xCA, 1})))
                        .isEmpty());
    }

    @Test
    void looksForANestedClassUnderEachOfTheNamesItsCanonicalNameMayStandFor() {
        assertThat(EnumConstants.paths("a.b.Outer.Inner"))
                .containsExactly("a/b/Outer/Inner.class", "a/b/Outer$Inner.class", "a/b$Outer$Inner.class");
    }

    private static Optional<byte[]> classFile(final String path) {
        try (InputStream in = EnumConstantsTest.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? Optional.empty() : Optional.of(in.readAllBytes());
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }
}
