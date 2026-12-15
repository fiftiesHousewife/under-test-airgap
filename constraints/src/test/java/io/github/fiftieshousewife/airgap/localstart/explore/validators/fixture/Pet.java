package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.Getter;

// A form's object a validator checks through its getters
@Getter
@SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "Only read as the class's bytecode, never run")
public class Pet {

    private String name;
    private Integer age;
}
