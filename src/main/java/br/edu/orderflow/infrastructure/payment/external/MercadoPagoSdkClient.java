package br.edu.orderflow.infrastructure.payment.external;

import java.util.UUID;

/**
 * [PADRÃO ESTRUTURAL: ADAPTER — Adaptee 2 (SDK Externo MercadoPago / Pix)]
 * Simulação fiel de um SDK brasileiro estilo MercadoPago / Pix.
 * Contrato incompatível com o domínio:
 * - Valor em double (reais)
 * - Nomenclatura em português e identificação por CPF do pagador
 * - Status retornado como código textual ("APROVADO", "RECUSADO", "ERRO_VALIDACAO")
 */
public class MercadoPagoSdkClient {

    public record MpPagamentoRetorno(String codigoTransacao, String statusCodigo, String descricao) {
    }

    public record MpEstornoRetorno(String codigoEstorno, String statusCodigo, String descricao) {
    }

    public MpPagamentoRetorno executarCobrancaPix(double valorReais, String cpfPagador, String referenciaExterna) {
        if (valorReais <= 0) {
            return new MpPagamentoRetorno(null, "ERRO_VALIDACAO", "Valor da cobrança Pix deve ser positivo.");
        }
        if (cpfPagador == null || cpfPagador.length() != 11) {
            return new MpPagamentoRetorno(null, "ERRO_VALIDACAO", "CPF do pagador inválido para emissão Pix.");
        }
        if (valorReais > 25000.00) {
            return new MpPagamentoRetorno(null, "RECUSADO", "Limite diário de transação Pix (R$ 25.000,00) excedido.");
        }
        String tx = "MP-PIX-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        return new MpPagamentoRetorno(
                tx,
                "APROVADO",
                String.format("Pix liquidado com sucesso para CPF %s (ref=%s, R$ %.2f)", cpfPagador, referenciaExterna, valorReais)
        );
    }

    public MpEstornoRetorno solicitarDevolucaoPix(String codigoTransacao, double valorReais) {
        if (codigoTransacao == null || !codigoTransacao.startsWith("MP-PIX-")) {
            return new MpEstornoRetorno(null, "RECUSADO", "Código de transação MercadoPago inválido.");
        }
        String estorno = "MP-REF-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        return new MpEstornoRetorno(
                estorno,
                "ESTORNADO",
                String.format("Devolução Pix concluída (R$ %.2f)", valorReais)
        );
    }
}
