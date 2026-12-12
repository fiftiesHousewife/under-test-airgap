package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.io.IOException;
import java.util.Map;

// A create at the top level of the small lending API, given the body sent
interface Create {

    Response made(Map<?, ?> body) throws IOException;
}
