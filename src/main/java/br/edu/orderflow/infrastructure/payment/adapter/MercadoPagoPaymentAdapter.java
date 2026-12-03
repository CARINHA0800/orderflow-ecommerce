package br.edu.orderflow.infrastructure.payment.adapter;

import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentRequest;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.gateway.RefundResult;
import br.edu.orderflow.infrastructure.payment.external.MercadoPagoSdkClient;

import java.math.BigDecimal;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Implementação Concreta (MercadoPago / Pix)]
 * Traduz o contrato de domínio PaymentGateway para o MercadoPagoSdkClient
 * (BigDecimal -> double, tradução do código textual "APROVADO" / "ESTORNADO").
 */
public class MercadoPagoPaymentAdapter implements PaymentGateway {

    // [PADRÃO ESTRUTURAL: ADAPTER] Referência ao Adaptee (SDK externo incompatível)
    private final MercadoPagoSdkClient mercadoPagoSdk;

    public MercadoPagoPaymentAdapter(MercadoPagoSdkClient mercadoPagoSdk) {
        this.mercadoPagoSdk = mercadoPagoSdk;
    }

    @Override
    public String providerName() {
        return "MercadoPago Pix";
    }

    @Override
    public PaymentResult charge(PaymentRequest request) {
        MercadoPagoSdkClient.MpPagamentoRetorno retorno = mercadoPagoSdk.executarCobrancaPix(
                request.amount().doubleValue(),
                request.customerCpf(),
                request.orderId()
        );

        boolean approved = "APROVADO".equalsIgnoreCase(retorno.statusCodigo());
        return new PaymentResult(
                approved,
                retorno.codigoTransacao(),
                providerName(),
                retorno.descricao()
        );
    }

    @Override
    public RefundResult refund(String transactionId, BigDecimal amount) {
        MercadoPagoSdkClient.MpEstornoRetorno retorno = mercadoPagoSdk.solicitarDevolucaoPix(
                transactionId,
                amount.doubleValue()
        );

        boolean refunded = "ESTORNADO".equalsIgnoreCase(retorno.statusCodigo());
        return new RefundResult(
                refunded,
                retorno.codigoEstorno(),
                providerName(),
                retorno.descricao()
        );
    }
}
