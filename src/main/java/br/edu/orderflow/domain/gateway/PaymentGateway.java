package br.edu.orderflow.domain.gateway;

import java.math.BigDecimal;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Interface Target]
 * Define o contrato uniforme e estável esperado pelo domínio de checkout,
 * isolando o sistema das APIs heterogêneas de gateways externos (Stripe, MercadoPago, PayPal).
 */
public interface PaymentGateway {
    String providerName();

    PaymentResult charge(PaymentRequest request);

    RefundResult refund(String transactionId, BigDecimal amount);
}
