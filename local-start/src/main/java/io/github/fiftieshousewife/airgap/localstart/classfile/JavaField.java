package io.github.fiftieshousewife.airgap.localstart.classfile;

import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * A field as its class file has it: its name, its type's descriptor ({@code Ljava/lang/String;}, {@code J}), its
 * access flags, and its annotations.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class JavaField {
    private static final int ENUM = 0x4000;

    String name;
    String descriptor;
    int access;
    Map<String, Map<String, Object>> annotations;

    /** @return whether it is one of an enum's constants */
    public boolean isEnumConstant() {
        return (access & ENUM) != 0;
    }
}
