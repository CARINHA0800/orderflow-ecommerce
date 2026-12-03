package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.OrderItem;

import java.math.BigDecimal;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy / Null Object (Sem Desconto)]
 * Estratégia neutra (evita verificações de null no domínio).
 */
public class NoDiscountStrategy implements DiscountStrategy {

    @Override
    public DiscountQuote calculateDiscount(BigDecimal subtotal, List<OrderItem> items) {
        return new DiscountQuote(BigDecimal.ZERO, "Sem desconto aplicado");
    }
}
