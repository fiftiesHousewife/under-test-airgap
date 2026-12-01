package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The shapes of answer an application reads: beans with setters, public fields, a creator, a renamed property, an
// enum, dates, a map, an optional, a list of beans, and a type that refers to itself.
@SuppressFBWarnings(value = {"UWF_UNWRITTEN_PUBLIC_OR_PROTECTED_FIELD", "UUF_UNUSED_PUBLIC_OR_PROTECTED_FIELD"},
        justification = "Jackson writes and reads their fields")
final class Shapes {

    private Shapes() {
    }

    enum Status { OPEN, CLOSED }

    static final class Rates {
        public String base;
        public Map<String, BigDecimal> rates;
        public LocalDate date;
        public Status status;
        public Optional<String> note;
        @JsonProperty("issued_by")
        public String issuedBy;
    }

    static final class Order {
        private final long id;
        private final List<Line> lines;

        @JsonCreator
        Order(@JsonProperty("id") final long id, @JsonProperty("lines") final List<Line> lines) {
            this.id = id;
            this.lines = lines;
        }

        long getId() {
            return id;
        }

        List<Line> getLines() {
            return lines;
        }
    }

    static final class Line {
        private String sku;
        private int quantity;

        public String getSku() {
            return sku;
        }

        public void setSku(final String sku) {
            this.sku = sku;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(final int quantity) {
            this.quantity = quantity;
        }
    }

    static final class Category {
        public String name;
        public Category parent;
        public List<Category> children;
    }
}
