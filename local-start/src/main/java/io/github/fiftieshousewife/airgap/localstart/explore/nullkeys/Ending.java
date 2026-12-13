package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.List;
import lombok.Value;
import org.objectweb.asm.tree.analysis.SourceValue;

// A frame a walk down an exception's frames read, and the values there that may have been the null one: those a call
// on the line was made on, or those the line passed the method further up
@Value
class Ending {

    ValueSources sources;
    List<SourceValue> values;
}
