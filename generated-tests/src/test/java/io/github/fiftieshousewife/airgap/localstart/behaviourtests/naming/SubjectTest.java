package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A class is named for its operation; for one whose name is a list of every command the path takes, for its method
// and path, as for one with no name.
class SubjectTest {

    private static Map<String, Object> sent(final String operation) {
        final Map<String, Object> behaviour = new HashMap<>();
        behaviour.put("group", "Client");
        behaviour.put("method", "POST");
        behaviour.put("operation", operation);
        return behaviour;
    }

    @Test
    void namesTheClassForItsOperationUnlessThatIsAList() {
        assertAll(
                () -> assertThat(Subject.of(sent("Activate a Client"), "/clients/{clientId}"))
                        .isEqualTo("client.ActivateAClient"),
                () -> assertThat(Subject.of(sent("Activate a Client | Close a Client | Reject a Client | Withdraw a"
                        + " Client | Reactivate a Client"), "/clients/{clientId}"))
                        .isEqualTo("client.PostClientsByClientId"));
    }
}
