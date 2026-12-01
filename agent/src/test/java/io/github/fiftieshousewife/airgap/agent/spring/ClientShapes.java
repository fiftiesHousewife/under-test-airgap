package io.github.fiftieshousewife.airgap.agent.spring;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.net.URI;
import java.util.List;
import java.util.function.Supplier;

// Objects shaped as each HTTP client's own are, in the fields and methods the agent reads: RestClient's response spec
// as in Spring 6.1 (holding its request) and as in 6.2 and later (holding the spec it came from, in a client with
// its converters), WebClient's as in Spring 5.3 (a request supplier) and as in 6 (its own fields), and Feign's
// response, which holds its request.
@SuppressFBWarnings(value = "URF_UNREAD_FIELD", justification = "The agent reads them by reflection, as it reads "
        + "the clients' own")
final class ClientShapes {

    static final URI URL = URI.create("http://127.0.0.1:1/api/rates");

    private ClientShapes() {
    }

    // An HTTP request, as Spring's HttpRequest is read
    public static final class Request {
        public String getMethod() {
            return "GET";
        }

        public URI getURI() {
            return URL;
        }
    }

    // A client, with its message converters, whose specs are inner classes, as RestClient's are
    static final class Client {
        private final List<Object> messageConverters;

        Client(final List<Object> messageConverters) {
            this.messageConverters = messageConverters;
        }

        final class HeadersSpec {
            private final String httpMethod;
            private final URI uri;

            HeadersSpec() {
                httpMethod = "POST";
                uri = URL;
            }
        }

        final class SpringSixTwoSpec {
            private final HeadersSpec requestHeadersSpec = new HeadersSpec();
        }

        final class SpringSixOneSpec {
            private final Request clientRequest = new Request();
        }
    }

    // WebClient's response spec in Spring 6: the method and URI are its own
    static final class WebClientSpec {
        private final String httpMethod;
        private final URI uri;

        WebClientSpec() {
            httpMethod = "GET";
            uri = URL;
        }
    }

    // WebClient's response spec in Spring 5.3: a supplier of the request
    static final class OldWebClientSpec {
        private final Supplier<Request> requestSupplier = Request::new;
    }

    // Feign's request and response
    public static final class FeignRequest {
        public String httpMethod() {
            return "GET";
        }

        public String url() {
            return URL.toString();
        }
    }

    public static final class FeignResponse {
        public FeignRequest request() {
            return new FeignRequest();
        }
    }

    // A decoder named as Feign's Gson decoder is, and one that doesn't say which library it uses
    static final class GsonDecoder {
    }

    static final class SpringDecoder {
    }

    // Spring's converters, by the names the agent goes by
    static final class MappingJackson2HttpMessageConverter {
    }

    static final class GsonHttpMessageConverter {
    }

    // Spring 7's, for Jackson 3
    static final class JacksonJsonHttpMessageConverter {
    }

    // Feign's, for Jackson 3
    static final class Jackson3Decoder {
    }
}
