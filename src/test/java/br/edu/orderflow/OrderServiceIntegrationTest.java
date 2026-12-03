package br.edu.orderflow;

import br.edu.orderflow.application.CreateOrderCommand;
import br.edu.orderflow.application.OrderService;
import br.edu.orderflow.application.QuotePreview;
import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.model.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceIntegrationTest {

    private final Customer customer = new Customer("CUST-1", "Lucas Mendes", "lucas@email.com", "98765432100");
    private final Address address = new Address("Av. Brasil, 500", "Rio de Janeiro", "RJ", "20000000", Region.SUDESTE);

    @Test
    void fluxoCompletoCriarPagarDespachar() {
        OrderService service = Main.createApplicationService();
        List<OrderItem> items = List.of(
                new OrderItem("PRD-01", "Teclado Mecânico", new BigDecimal("400.00"), 1, new BigDecimal("0.80"))
        );

        QuotePreview quote = service.simulateQuote(items, address, ShippingType.PAC, "WELCOME10", false);
        assertEquals(new BigDecimal("360.00"), quote.estimatedTotal());

        Order order = service.createOrder(new CreateOrderCommand(
                customer, address, null, items, ShippingType.PAC, "WELCOME10", false, null, null
        ));
        assertEquals(quote.estimatedTotal(), order.getTotalAmount());

        PaymentResult pay = service.payOrder(order.getId(), PaymentMethod.STRIPE_CARD, "tok_visa_ok");
        assertTrue(pay.approved());
        assertEquals(OrderStatus.PAID, service.getOrder(order.getId()).getStatus());

        Order shipped = service.shipOrder(order.getId());
        assertEquals(OrderStatus.SHIPPED, shipped.getStatus());
        assertEquals(3, shipped.getHistory().size());

        // Pedido já despachado não pode ser cancelado
        assertThrows(DomainException.class, () -> service.cancelOrder(order.getId(), "Desistência"));
    }

    @Test
    void cancelarPedidoPagoDeveAcionarEstornoAutomaticoNoAdapter() {
        OrderService service = Main.createApplicationService();
        Order order = service.createOrder(new CreateOrderCommand(
                customer,
                address,
                null,
                List.of(new OrderItem("PRD-03", "Headset", new BigDecimal("250.00"), 1, new BigDecimal("0.40"))),
                ShippingType.STORE_PICKUP,
                null,
                false,
                null,
                null
        ));

        PaymentResult pay = service.payOrder(order.getId(), PaymentMethod.MERCADO_PAGO_PIX, null);
        assertTrue(pay.approved());

        Order cancelled = service.cancelOrder(order.getId(), "Troca de endereço");
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertNotNull(cancelled.getRefundTransactionId());
        assertTrue(cancelled.getRefundTransactionId().startsWith("MP-REF-"));
    }
}
