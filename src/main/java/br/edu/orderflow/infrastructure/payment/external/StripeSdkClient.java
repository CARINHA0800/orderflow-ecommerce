package br.edu.orderflow.infrastructure.payment.external;

import java.util.UUID;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Adaptee 1 (SDK Externo Stripe)]
 * Simulação fiel de um SDK externo estilo Stripe.
 * Contrato incompatível com o domínio:
 * - Valor em centavos (long), não BigDecimal
 * - Exige token de cartão no formato "tok_..." e moeda ISO-4217
 * - Retorna objeto específico StripeChargeResponse
 */
public class StripeSdkClient {

    public record StripeChargeResponse(String chargeId, boolean succeeded, String failureCode, String failureMessage) {
    }

    public record StripeRefundResponse(String refundId, boolean succeeded, String message) {
    }

    public StripeChargeResponse createCharge(String cardToken, long amountInCents, String currencyIso, String idempotencyKey) {
        if (amountInCents <= 0) {
            return new StripeChargeResponse(null, false, "invalid_amount", "Amount in cents must be positive");
        }
        if (cardToken == null || !cardToken.startsWith("tok_")) {
            return new StripeChargeResponse(null, false, "invalid_token", "Stripe card token must start with 'tok_'");
        }
        if ("tok_declined".equalsIgnoreCase(cardToken)) {
            return new StripeChargeResponse(null, false, "card_declined", "Insufficient funds on card");
        }
        String chargeId = "ch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        return new StripeChargeResponse(
                chargeId,
                true,
                null,
                "Stripe charge captured (" + amountInCents + " " + currencyIso + ") [key=" + idempotencyKey + "]"
        );
    }

    public StripeRefundResponse createRefund(String chargeId, long amountInCents) {
        if (chargeId == null || !chargeId.startsWith("ch_")) {
            return new StripeRefundResponse(null, false, "Invalid Stripe chargeId");
        }
        String refundId = "re_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        return new StripeRefundResponse(refundId, true, "Stripe refund settled for " + amountInCents + " cents");
    }
}
