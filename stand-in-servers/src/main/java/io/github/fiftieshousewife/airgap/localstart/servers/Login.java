package io.github.fiftieshousewife.airgap.localstart.servers;

import java.util.Collections;
import java.util.Map;
import lombok.Value;

/**
 * How the explorer's requests are logged in: the headers sent with each, such as a token signed with the loop's key
 * where a login server's keys are stood in for, and the name of the user the token is for, which the application may
 * look up in its own tables. {@link #NONE} has no headers and no user; {@link #SUBJECT} is the subject of the token
 * the loop signs, the user the explorer's requests are logged in as.
 */
@Value
public class Login {

    public static final Login NONE = new Login(Collections.emptyMap(), null);

    public static final String SUBJECT = "airgap";

    Map<String, String> headers;
    String user;
}
