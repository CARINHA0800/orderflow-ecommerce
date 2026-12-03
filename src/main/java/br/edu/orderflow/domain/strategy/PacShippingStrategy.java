package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.ShippingType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy (Frete PAC)]
 * Estratégia concreta de frete econômico (PAC):
 * - Frete grátis para pedidos com subtotal >= R$ 300,00
 * - Caso contrário: taxa base (R$ 15,00) + R$ 4,50/kg * multiplicador da região
 */
public class PacShippingStrategy implements ShippingStrategy {

    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("300.00");
    private static final BigDecimal BASE_FEE = new BigDecimal("15.00");
    private static final BigDecimal COST_PER_KG = new BigDecimal("4.50");

    @Override
    public ShippingType type() {
        return ShippingType.PAC;
    }

    @Override
    public ShippingQuote calculate(List<OrderItem> items, Address destination, BigDecimal subtotal) {
        int days = destination.region().basePacDays();

        if (subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0) {
            return new ShippingQuote(
                    BigDecimal.ZERO,
                    days,
                    "Correios PAC (Frete Grátis para pedidos a partir de R$ 300,00)"
            );
        }

        BigDecimal totalWeight = items.stream()
                .map(OrderItem::totalWeightKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal weightFee = totalWeight.multiply(COST_PER_KG);
        BigDecimal cost = BASE_FEE.add(weightFee)
                .multiply(destination.region().distanceMultiplier())
                .setScale(2, RoundingMode.HALF_UP);

        return new ShippingQuote(
                cost,
                days,
                "Correios PAC — entrega econômica para " + destination.region().name()
        );
    }
}
