package br.edu.orderflow.domain.gateway;

public record RefundResult(
        boolean refunded,
        String refundId,
        String providerName,
        String message
) {
}
