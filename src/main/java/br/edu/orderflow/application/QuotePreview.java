package br.edu.orderflow.application;

import br.edu.orderflow.domain.model.ShippingType;
import br.edu.orderflow.domain.strategy.DiscountQuote;
import br.edu.orderflow.domain.strategy.ShippingQuote;

import java.math.BigDecimal;

public record QuotePreview(
        BigDecimal itemsSubtotal,
        ShippingType shippingType,
        ShippingQuote shippingQuote,
        DiscountQuote discountQuote,
        BigDecimal giftWrapCost,
        BigDecimal estimatedTotal
) {
}
