package br.edu.orderflow.domain.strategy;

import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.model.OrderItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * [PADRÃO COMPORTAMENTAL: STRATEGY — Concrete Strategy (Cupom Percentual)]
 * Estratégia concreta de cupom percentual com valor mínimo de pedido e teto máximo de desconto.
 */
public class PercentageCouponStrategy implements DiscountStrategy {

    private final String code;
    private final BigDecimal percentage;
    private final BigDecimal minSubtotal;
    private final BigDecimal maxDiscountCap;

    public PercentageCouponStrategy(String code, BigDecimal percentage, BigDecimal minSubtotal, BigDecimal maxDiscountCap) {
        if (code == null || code.isBlank()) {
            throw new DomainException("Código do cupom é obrigatório.");
        }
        if (percentage == null || percentage.compareTo(BigDecimal.ZERO) <= 0 || percentage.compareTo(new BigDecimal("0.80")) > 0) {
            throw new DomainException("Percentual do cupom deve estar entre 0% e 80%.");
        }
        this.code = code.trim().toUpperCase();
        this.percentage = percentage;
        this.minSubtotal = minSubtotal != null ? minSubtotal : BigDecimal.ZERO;
        this.maxDiscountCap = maxDiscountCap;
    }

    @Override
    public DiscountQuote calculateDiscount(BigDecimal subtotal, List<OrderItem> items) {
        if (subtotal.compareTo(minSubtotal) < 0) {
            throw new DomainException(String.format(
                    "Cupom %s exige subtotal mínimo de R$ %.2f (atual: R$ %.2f).",
                    code, minSubtotal, subtotal
            ));
        }

        BigDecimal rawDiscount = subtotal.multiply(percentage).setScale(2, RoundingMode.HALF_UP);
        BigDecimal finalDiscount = (maxDiscountCap != null && rawDiscount.compareTo(maxDiscountCap) > 0)
                ? maxDiscountCap
                : rawDiscount;

        int pct = percentage.multiply(new BigDecimal("100")).intValue();
        String capInfo = maxDiscountCap != null ? String.format(" (teto R$ %.2f)", maxDiscountCap) : "";
        return new DiscountQuote(
                finalDiscount,
                String.format("Cupom %s (%d%%%s)", code, pct, capInfo)
        );
    }
}
