package br.edu.orderflow.domain.strategy;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record DiscountQuote(BigDecimal amount, String description) {
    public DiscountQuote {
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }
}
