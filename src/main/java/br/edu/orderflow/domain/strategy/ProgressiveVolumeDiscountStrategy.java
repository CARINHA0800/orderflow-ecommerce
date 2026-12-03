package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.model.OrderItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy (Desconto Progressivo por Volume)]
 * Estratégia concreta de desconto progressivo por volume de itens (atacarejo / combo):
 * - 3 a 4 unidades totais: 5%
 * - 5 a 9 unidades totais: 10%
 * - 10 ou mais unidades totais: 15%
 */
public class ProgressiveVolumeDiscountStrategy implements DiscountStrategy {

    @Override
    public DiscountQuote calculateDiscount(BigDecimal subtotal, List<OrderItem> items) {
        int totalUnits = items.stream().mapToInt(OrderItem::quantity).sum();

        BigDecimal rate;
        String label;
        if (totalUnits >= 10) {
            rate = new BigDecimal("0.15");
            label = "Desconto Progressivo por Volume (15% para 10+ unidades)";
        } else if (totalUnits >= 5) {
            rate = new BigDecimal("0.10");
            label = "Desconto Progressivo por Volume (10% para 5+ unidades)";
        } else if (totalUnits >= 3) {
            rate = new BigDecimal("0.05");
            label = "Desconto Progressivo por Volume (5% para 3+ unidades)";
        } else {
            return new DiscountQuote(
                    BigDecimal.ZERO,
                    "Desconto Progressivo não atingido (mínimo 3 unidades; atual: " + totalUnits + ")"
            );
        }

        BigDecimal discount = subtotal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return new DiscountQuote(discount, label);
    }
}
