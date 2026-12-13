package io.github.fiftieshousewife.airgap.localstart.explore.lending.standingorders;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;

// The body of a standing order, as Bean Validation declares its limits; the document made from it holds none
@Getter
public class PostStandingOrdersRequest {

    public static final int MOST_MONTHS = 36;
    public static final int CURRENCY_LETTERS = 3;

    @NotNull
    @Size(max = CURRENCY_LETTERS)
    private String currency;
    @NotNull
    @Min(1)
    @Max(MOST_MONTHS)
    private Integer months;
}
