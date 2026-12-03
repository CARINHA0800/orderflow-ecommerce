package br.edu.orderflow.domain.model;

import br.edu.orderflow.domain.exception.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record OrderItem(
        String productId,
        String name,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal weightKg
) {
    public OrderItem {
        if (productId == null || productId.isBlank()) {
            throw new DomainException("ID do produto é obrigatório.");
        }
        if (name == null || name.isBlank()) {
            throw new DomainException("Nome do produto é obrigatório.");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("Preço unitário deve ser maior que zero.");
        }
        if (quantity <= 0) {
            throw new DomainException("Quantidade do item deve ser maior que zero.");
        }
        if (weightKg == null || weightKg.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException("Peso do item não pode ser negativo.");
        }
        unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        weightKg = weightKg.setScale(3, RoundingMode.HALF_UP);
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal totalWeightKg() {
        return weightKg.multiply(BigDecimal.valueOf(quantity)).setScale(3, RoundingMode.HALF_UP);
    }
}
