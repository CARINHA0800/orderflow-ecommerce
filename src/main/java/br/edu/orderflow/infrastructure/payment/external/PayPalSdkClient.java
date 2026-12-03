package br.edu.orderflow.infrastructure.payment.external;

import java.util.UUID;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Adaptee 3 (SDK Externo PayPal REST)]
 * Simulação fiel de um SDK estilo PayPal REST.
 * Contrato incompatível com o domínio:
 * - Valor enviado como String formatada com ponto decimal ("199.90") + moeda separada
 * - Retorna código numérico HTTP-like (201 = aprovado, 422 = recusado)
 */
public class PayPalSdkClient {

    public record PayPalTransaction(String txId, int statusCode, String detail) {
    }

    public PayPalTransaction captureOrder(String formattedAmount, String currency, String payerEmail, String referenceId) {
        if (payerEmail == null || !payerEmail.contains("@")) {
            return new PayPalTransaction(null, 422, "Payer email is required by PayPal");
        }
        if (payerEmail.toLowerCase().contains("blocked")) {
            return new PayPalTransaction(null, 403, "PayPal account is temporarily restricted");
        }
        String txId = "PAYID-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        return new PayPalTransaction(
                txId,
                201,
                "PayPal capture completed for " + currency + " " + formattedAmount + " (order " + referenceId + ")"
        );
    }

    public PayPalTransaction refundCapture(String txId, String formattedAmount, String currency) {
        if (txId == null || !txId.startsWith("PAYID-")) {
            return new PayPalTransaction(null, 404, "PayPal capture ID not found");
        }
        String refId = "PAYREF-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        return new PayPalTransaction(refId, 201, "PayPal refund processed for " + currency + " " + formattedAmount);
    }
}
