package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.ShippingType;

import java.math.BigDecimal;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Interface Strategy (Frete)]
 * Encapsula algoritmos intercambiáveis de cálculo de frete e prazo de entrega.
 */
public interface ShippingStrategy {
    ShippingType type();

    ShippingQuote calculate(List<OrderItem> items, Address destination, BigDecimal subtotal);
}
