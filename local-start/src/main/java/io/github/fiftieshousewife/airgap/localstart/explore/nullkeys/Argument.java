package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import lombok.Value;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.analysis.SourceValue;

// A value a call was passed, with the type of the parameter it was passed for
@Value
class Argument {

    SourceValue value;
    Type type;
}
