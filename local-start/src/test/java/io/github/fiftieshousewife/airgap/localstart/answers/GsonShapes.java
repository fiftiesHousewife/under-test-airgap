package io.github.fiftieshousewife.airgap.localstart.answers;

import com.google.gson.annotations.SerializedName;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// The shapes of answer an application reads with Gson: private fields with no setters, a renamed field, an inherited
// field, a transient and a static one Gson skips, an enum, a map, a list of beans, a generic page of items, an
// interface
// Gson can read only as null, and a type that refers to itself.
@SuppressFBWarnings(value = {"UWF_UNWRITTEN_FIELD", "UUF_UNUSED_FIELD", "URF_UNREAD_FIELD"},
        justification = "Gson writes and reads their fields")
final class GsonShapes {

    private GsonShapes() {
    }

    static class Dated {
        String source;
    }

    static final class Rates extends Dated {
        static String ignoredStatic = "x";
        private String base;
        private Map<String, BigDecimal> rates;
        private Shapes.Status status;
        @SerializedName("issued_by")
        private String issuedBy;
        private transient String cached;
        private Runnable callback;

        String getBase() {
            return base;
        }

        Map<String, BigDecimal> getRates() {
            return rates;
        }

        Shapes.Status getStatus() {
            return status;
        }

        String getIssuedBy() {
            return issuedBy;
        }

        String getSource() {
            return source;
        }

        Runnable getCallback() {
            return callback;
        }

        String getCached() {
            return cached;
        }
    }

    static final class Page<T> {
        private List<T> items;
        private int total;

        List<T> getItems() {
            return items;
        }

        int getTotal() {
            return total;
        }
    }

    static final class Category {
        private String name;
        private Category parent;
        private List<Category> children;

        String getName() {
            return name;
        }

        Category getParent() {
            return parent;
        }

        List<Category> getChildren() {
            return children;
        }
    }
}
