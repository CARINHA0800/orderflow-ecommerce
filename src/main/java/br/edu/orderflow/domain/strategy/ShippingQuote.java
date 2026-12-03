package br.edu.orderflow.domain.strategy;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record ShippingQuote(BigDecimal cost, int estimatedBusinessDays, String description) {
    public ShippingQuote {
        cost = cost.setScale(2, RoundingMode.HALF_UP);
    }
}
