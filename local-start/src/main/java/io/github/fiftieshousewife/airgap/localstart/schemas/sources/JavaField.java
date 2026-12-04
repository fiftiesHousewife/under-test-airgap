package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import java.util.Map;
import lombok.Value;

// A field as its class file has it: its name, its type's descriptor (Ljava/lang/String;, J), its access flags, and its
// annotations.
@Value
class JavaField {
    String name;
    String descriptor;
    int access;
    Map<String, Map<String, Object>> annotations;
}
