package br.edu.orderflow.domain.gateway;

public record PaymentResult(
        boolean approved,
        String transactionId,
        String providerName,
        String message
) {
}
