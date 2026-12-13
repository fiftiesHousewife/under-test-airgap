package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;

// A request body with each kind of constraint, one property sent by the name Jackson gives it, and a collection whose
// size isn't a length
@Getter
public class PostTransferRequest extends Request {

    public static final int MOST_MONTHS = 36;

    @NotBlank
    @Size(max = 3)
    @JsonProperty("currencyCode")
    private String currency;
    @Min(1)
    @Max(MOST_MONTHS)
    private Integer termInMonths;
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal amount;
    @Positive
    private Integer count;
    @Pattern(regexp = "[A-Z]{2}")
    private String country;
    @Size(max = 5)
    private List<String> tags;
    private String note;
}
