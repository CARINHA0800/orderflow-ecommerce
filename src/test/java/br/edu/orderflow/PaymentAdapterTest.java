package br.edu.orderflow;

import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentRequest;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.gateway.RefundResult;
import br.edu.orderflow.infrastructure.payment.adapter.MercadoPagoPaymentAdapter;
import br.edu.orderflow.infrastructure.payment.adapter.PayPalPaymentAdapter;
import br.edu.orderflow.infrastructure.payment.adapter.StripePaymentAdapter;
import br.edu.orderflow.infrastructure.payment.external.MercadoPagoSdkClient;
import br.edu.orderflow.infrastructure.payment.external.PayPalSdkClient;
import br.edu.orderflow.infrastructure.payment.external.StripeSdkClient;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PaymentAdapterTest {

    @Test
    void stripeAdapterDeveConverterParaCentavosEAprovarOuRecusar() {
        PaymentGateway stripe = new StripePaymentAdapter(new StripeSdkClient());

        PaymentResult ok = stripe.charge(new PaymentRequest("ORD-1", new BigDecimal("199.95"), "a@b.com", "12345678901", "tok_visa_123"));
        assertTrue(ok.approved());
        assertNotNull(ok.transactionId());
        assertTrue(ok.transactionId().startsWith("ch_"));
        assertTrue(ok.message().contains("19995 BRL"));

        RefundResult refund = stripe.refund(ok.transactionId(), new BigDecimal("199.95"));
        assertTrue(refund.refunded());
        assertTrue(refund.refundId().startsWith("re_"));

        PaymentResult declined = stripe.charge(new PaymentRequest("ORD-2", new BigDecimal("50.00"), "a@b.com", "12345678901", "tok_declined"));
        assertFalse(declined.approved());
        assertTrue(declined.message().contains("card_declined"));
    }

    @Test
    void mercadoPagoAdapterDeveTraduzirStatusTextualELimitePix() {
        PaymentGateway mp = new MercadoPagoPaymentAdapter(new MercadoPagoSdkClient());

        PaymentResult ok = mp.charge(new PaymentRequest("ORD-3", new BigDecimal("420.50"), "a@b.com", "12345678901", null));
        assertTrue(ok.approved());
        assertTrue(ok.transactionId().startsWith("MP-PIX-"));

        RefundResult refund = mp.refund(ok.transactionId(), new BigDecimal("420.50"));
        assertTrue(refund.refunded());
        assertTrue(refund.refundId().startsWith("MP-REF-"));

        PaymentResult overLimit = mp.charge(new PaymentRequest("ORD-4", new BigDecimal("30000.00"), "a@b.com", "12345678901", null));
        assertFalse(overLimit.approved());
    }

    @Test
    void payPalAdapterDeveFormatarValorEMapearStatusNumerico() {
        PaymentGateway paypal = new PayPalPaymentAdapter(new PayPalSdkClient());

        PaymentResult ok = paypal.charge(new PaymentRequest("ORD-5", new BigDecimal("89.90"), "cliente@email.com", "12345678901", null));
        assertTrue(ok.approved());
        assertTrue(ok.transactionId().startsWith("PAYID-"));
        assertTrue(ok.message().contains("BRL 89.90"));

        PaymentResult blocked = paypal.charge(new PaymentRequest("ORD-6", new BigDecimal("89.90"), "blocked@email.com", "12345678901", null));
        assertFalse(blocked.approved());
    }
}
