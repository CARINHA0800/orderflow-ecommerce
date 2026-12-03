package br.edu.orderflow.infrastructure.payment.adapter;

import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentRequest;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.gateway.RefundResult;
import br.edu.orderflow.infrastructure.payment.external.StripeSdkClient;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Implementação Concreta (Stripe)]
 * Traduz o contrato de domínio PaymentGateway para o contrato específico do StripeSdkClient
 * (conversão de BigDecimal para centavos em long, moeda ISO e tradução de respostas).
 */
public class StripePaymentAdapter implements PaymentGateway {

    // [PADRÃO ESTRUTURAL: ADAPTER] Referência ao Adaptee (SDK externo incompatível)
    private final StripeSdkClient stripeSdk;

    public StripePaymentAdapter(StripeSdkClient stripeSdk) {
        this.stripeSdk = stripeSdk;
    }

    @Override
    public String providerName() {
        return "Stripe Gateway";
    }

    @Override
    public PaymentResult charge(PaymentRequest request) {
        long amountInCents = toCents(request.amount());
        String cardToken = (request.paymentCredential() == null || request.paymentCredential().isBlank())
                ? "tok_visa_default"
                : request.paymentCredential().trim();

        StripeSdkClient.StripeChargeResponse response = stripeSdk.createCharge(
                cardToken,
                amountInCents,
                "BRL",
                "idem-" + request.orderId()
        );

        String message = response.succeeded()
                ? response.failureMessage()
                : response.failureCode() + ": " + response.failureMessage();

        return new PaymentResult(
                response.succeeded(),
                response.chargeId(),
                providerName(),
                message
        );
    }

    @Override
    public RefundResult refund(String transactionId, BigDecimal amount) {
        long amountInCents = toCents(amount);
        StripeSdkClient.StripeRefundResponse response = stripeSdk.createRefund(transactionId, amountInCents);
        return new RefundResult(
                response.succeeded(),
                response.refundId(),
                providerName(),
                response.message()
        );
    }

    private long toCents(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
