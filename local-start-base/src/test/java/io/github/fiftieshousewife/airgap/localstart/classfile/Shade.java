package io.github.fiftieshousewife.airgap.localstart.classfile;

import java.lang.annotation.ElementType;

// An enum with a field and an annotation, for ClassFileTest
@Labelled(name = "shade", size = 3, kind = ElementType.TYPE, tags = {"light", "dark"}, type = String.class)
enum Shade {
    LIGHT(1L), DARK(2L);

    private final long weight;

    Shade(final long weight) {
        this.weight = weight;
    }

    long heaviness() {
        return weight;
    }
}
