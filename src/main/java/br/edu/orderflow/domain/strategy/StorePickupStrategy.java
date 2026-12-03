package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.ShippingType;

import java.math.BigDecimal;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy (Retirada em Loja)]
 * Estratégia concreta de retirada em loja física:
 * - Custo zero e disponibilidade em 1 dia útil
 */
public class StorePickupStrategy implements ShippingStrategy {

    @Override
    public ShippingType type() {
        return ShippingType.STORE_PICKUP;
    }

    @Override
    public ShippingQuote calculate(List<OrderItem> items, Address destination, BigDecimal subtotal) {
        return new ShippingQuote(
                BigDecimal.ZERO,
                1,
                "Retirada em Loja Física (sem custo de frete)"
        );
    }
}
