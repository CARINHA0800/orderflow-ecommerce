package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.ShippingType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy (Frete SEDEX)]
 * Estratégia concreta de frete expresso (SEDEX):
 * - Não possui isenção por valor mínimo
 * - Taxa base (R$ 29,90) + R$ 9,50/kg * multiplicador da região
 * - Prazo reduzido conforme a região
 */
public class SedexShippingStrategy implements ShippingStrategy {

    private static final BigDecimal BASE_FEE = new BigDecimal("29.90");
    private static final BigDecimal COST_PER_KG = new BigDecimal("9.50");

    @Override
    public ShippingType type() {
        return ShippingType.SEDEX;
    }

    @Override
    public ShippingQuote calculate(List<OrderItem> items, Address destination, BigDecimal subtotal) {
        BigDecimal totalWeight = items.stream()
                .map(OrderItem::totalWeightKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cost = BASE_FEE.add(totalWeight.multiply(COST_PER_KG))
                .multiply(destination.region().distanceMultiplier())
                .setScale(2, RoundingMode.HALF_UP);

        return new ShippingQuote(
                cost,
                destination.region().baseSedexDays(),
                "SEDEX Expresso — entrega prioritária para " + destination.region().name()
        );
    }
}
