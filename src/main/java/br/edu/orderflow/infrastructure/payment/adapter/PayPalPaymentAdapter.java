package br.edu.orderflow.infrastructure.payment.adapter;

import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentRequest;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.gateway.RefundResult;
import br.edu.orderflow.infrastructure.payment.external.PayPalSdkClient;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Implementação Concreta (PayPal)]
 * Traduz o contrato de domínio PaymentGateway para o PayPalSdkClient
 * (formatação de valor decimal em String com Locale.US e mapeamento de statusCode HTTP 201).
 */
public class PayPalPaymentAdapter implements PaymentGateway {

    // [PADRÃO ESTRUTURAL: ADAPTER] Referência ao Adaptee (SDK externo incompatível)
    private final PayPalSdkClient payPalSdk;

    public PayPalPaymentAdapter(PayPalSdkClient payPalSdk) {
        this.payPalSdk = payPalSdk;
    }

    @Override
    public String providerName() {
        return "PayPal Checkout";
    }

    @Override
    public PaymentResult charge(PaymentRequest request) {
        String formattedAmount = String.format(Locale.US, "%.2f", request.amount());
        String payerEmail = (request.paymentCredential() != null && request.paymentCredential().contains("@"))
                ? request.paymentCredential().trim()
                : request.customerEmail();

        PayPalSdkClient.PayPalTransaction tx = payPalSdk.captureOrder(
                formattedAmount,
                "BRL",
                payerEmail,
                request.orderId()
        );

        boolean approved = tx.statusCode() == 201;
        return new PaymentResult(
                approved,
                tx.txId(),
                providerName(),
                tx.detail()
        );
    }

    @Override
    public RefundResult refund(String transactionId, BigDecimal amount) {
        String formattedAmount = String.format(Locale.US, "%.2f", amount);
        PayPalSdkClient.PayPalTransaction tx = payPalSdk.refundCapture(transactionId, formattedAmount, "BRL");
        boolean refunded = tx.statusCode() == 201;
        return new RefundResult(
                refunded,
                tx.txId(),
                providerName(),
                tx.detail()
        );
    }
}
