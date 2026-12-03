package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.OrderItem;

import java.math.BigDecimal;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Interface Strategy (Desconto)]
 * Encapsula regras comerciais variáveis de desconto aplicáveis a um pedido.
 */
public interface DiscountStrategy {
    DiscountQuote calculateDiscount(BigDecimal subtotal, List<OrderItem> items);
}
