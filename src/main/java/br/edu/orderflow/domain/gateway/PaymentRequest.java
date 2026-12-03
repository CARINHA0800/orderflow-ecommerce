package br.edu.orderflow.domain.gateway;

import java.math.BigDecimal;

public record PaymentRequest(
        String orderId,
        BigDecimal amount,
        String customerEmail,
        String customerCpf,
        String paymentCredential
) {
}
