package br.edu.orderflow;

import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.Customer;
import br.edu.orderflow.domain.model.Order;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.OrderStatus;
import br.edu.orderflow.domain.model.Region;
import br.edu.orderflow.domain.strategy.PacShippingStrategy;
import br.edu.orderflow.domain.strategy.PercentageCouponStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OrderBuilderTest {

    private final Customer customer = new Customer("C-1", "Ana Costa", "ana@email.com", "12345678901");
    private final Address address = new Address("Rua A, 10", "Curitiba", "PR", "80000000", Region.SUL);
    private final OrderItem item = new OrderItem("P-1", "Teclado", new BigDecimal("200.00"), 2, new BigDecimal("0.80"));

    @Test
    void deveConstruirPedidoCompletoComInvariantesETotalCorreto() {
        Order order = Order.builder()
                .customer(customer)
                .shippingAddress(address)
                .addItem(item)
                .shippingStrategy(new PacShippingStrategy())
                .discountStrategy(new PercentageCouponStrategy("WELCOME10", new BigDecimal("0.10"), new BigDecimal("100.00"), new BigDecimal("80.00")), "WELCOME10")
                .withGiftWrap("Feliz aniversário!")
                .deliveryNotes("Tocar interfone 202")
                .build();

        // Subtotal = 400.00 | Desconto 10% = 40.00 | PAC >= 300 = 0.00 | Embrulho = 14.90 -> Total = 374.90
        assertEquals(new BigDecimal("400.00"), order.getItemsSubtotal());
        assertEquals(new BigDecimal("40.00"), order.getDiscountQuote().amount());
        assertEquals(new BigDecimal("0.00"), order.getShippingQuote().cost());
        assertEquals(new BigDecimal("14.90"), order.getGiftWrapCost());
        assertEquals(new BigDecimal("374.90"), order.getTotalAmount());
        assertEquals(OrderStatus.CREATED, order.getStatus());
        assertEquals(address, order.getBillingAddress());
        assertEquals("Feliz aniversário!", order.getGiftMessage());
    }

    @Test
    void deveRejeitarPedidoSemItens() {
        DomainException ex = assertThrows(DomainException.class, () ->
                Order.builder()
                        .customer(customer)
                        .shippingAddress(address)
                        .shippingStrategy(new PacShippingStrategy())
                        .build()
        );
        assertTrue(ex.getMessage().contains("pelo menos 1 item"));
    }

    @Test
    void deveRejeitarMensagemDePresenteSemEmbrulhoAtivado() {
        DomainException ex = assertThrows(DomainException.class, () ->
                Order.builder()
                        .customer(customer)
                        .shippingAddress(address)
                        .addItem(item)
                        .shippingStrategy(new PacShippingStrategy())
                        .giftMessageOnlyForValidation(false, "Parabéns!")
                        .build()
        );
        assertTrue(ex.getMessage().contains("embrulho para presente"));
    }

    @Test
    void deveGarantirListaDeItensImutavelAposBuild() {
        Order order = Order.builder()
                .customer(customer)
                .shippingAddress(address)
                .addItem(item)
                .shippingStrategy(new PacShippingStrategy())
                .build();

        assertThrows(UnsupportedOperationException.class, () -> order.getItems().add(item));
    }
}
