package br.edu.orderflow;

import br.edu.orderflow.application.CreateOrderCommand;
import br.edu.orderflow.application.OrderService;
import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.Customer;
import br.edu.orderflow.domain.model.Order;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.PaymentMethod;
import br.edu.orderflow.domain.model.Region;
import br.edu.orderflow.domain.model.ShippingType;
import br.edu.orderflow.domain.repository.OrderRepository;
import br.edu.orderflow.domain.strategy.DiscountStrategy;
import br.edu.orderflow.domain.strategy.PacShippingStrategy;
import br.edu.orderflow.domain.strategy.PercentageCouponStrategy;
import br.edu.orderflow.domain.strategy.ProgressiveVolumeDiscountStrategy;
import br.edu.orderflow.domain.strategy.SedexShippingStrategy;
import br.edu.orderflow.domain.strategy.ShippingStrategy;
import br.edu.orderflow.domain.strategy.StorePickupStrategy;
import br.edu.orderflow.infrastructure.payment.adapter.MercadoPagoPaymentAdapter;
import br.edu.orderflow.infrastructure.payment.adapter.PayPalPaymentAdapter;
import br.edu.orderflow.infrastructure.payment.adapter.StripePaymentAdapter;
import br.edu.orderflow.infrastructure.payment.external.MercadoPagoSdkClient;
import br.edu.orderflow.infrastructure.payment.external.PayPalSdkClient;
import br.edu.orderflow.infrastructure.payment.external.StripeSdkClient;
import br.edu.orderflow.infrastructure.persistence.InMemoryOrderRepository;
import br.edu.orderflow.presentation.http.OrderController;
import br.edu.orderflow.presentation.http.OrderHttpServer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Raiz de Composição (Composition Root) da aplicação OrderFlow.
 *
 * Monta explicitamente as dependências (injeção por construtor, sem Singletons globais)
 * e inicia o servidor HTTP REST ou executa a demonstração CLI (--demo).
 */
public class Main {

    public static OrderService createApplicationService() {
        OrderRepository repository = new InMemoryOrderRepository();

        // [PADRÃO COMPORTAMENTAL: STRATEGY] Composição das estratégias concretas de frete (ShippingStrategy)
        Map<ShippingType, ShippingStrategy> shippingStrategies = Map.of(
                ShippingType.PAC, new PacShippingStrategy(),
                ShippingType.SEDEX, new SedexShippingStrategy(),
                ShippingType.STORE_PICKUP, new StorePickupStrategy()
        );

        // [PADRÃO COMPORTAMENTAL: STRATEGY] Composição das estratégias concretas de desconto (DiscountStrategy)
        Map<String, DiscountStrategy> discountStrategies = Map.of(
                "WELCOME10", new PercentageCouponStrategy("WELCOME10", new BigDecimal("0.10"), new BigDecimal("100.00"), new BigDecimal("80.00")),
                "BLACK20", new PercentageCouponStrategy("BLACK20", new BigDecimal("0.20"), new BigDecimal("250.00"), new BigDecimal("200.00")),
                "VOLUME", new ProgressiveVolumeDiscountStrategy()
        );

        // [PADRÃO ESTRUTURAL: ADAPTER] Composição dos Adapters envolvendo os SDKs externos (Adaptees)
        Map<PaymentMethod, PaymentGateway> paymentGateways = Map.of(
                PaymentMethod.STRIPE_CARD, new StripePaymentAdapter(new StripeSdkClient()),
                PaymentMethod.MERCADO_PAGO_PIX, new MercadoPagoPaymentAdapter(new MercadoPagoSdkClient()),
                PaymentMethod.PAYPAL, new PayPalPaymentAdapter(new PayPalSdkClient())
        );

        return new OrderService(repository, shippingStrategies, discountStrategies, paymentGateways);
    }

    public static void main(String[] args) throws Exception {
        OrderService service = createApplicationService();

        if (args.length > 0 && "--demo".equalsIgnoreCase(args[0])) {
            runCliDemo(service);
            return;
        }

        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                port = 8080;
            }
        }

        OrderController controller = new OrderController(service);
        OrderHttpServer server = new OrderHttpServer(port, controller);
        server.start();

        System.out.println("============================================================");
        System.out.println("  OrderFlow API iniciada com sucesso!");
        System.out.println("  Painel Interativo : http://localhost:" + server.getPort() + "/");
        System.out.println("  Health Check      : http://localhost:" + server.getPort() + "/api/health");
        System.out.println("  Catálogo          : http://localhost:" + server.getPort() + "/api/catalog");
        System.out.println("  Pedidos (REST)    : http://localhost:" + server.getPort() + "/api/orders");
        System.out.println("  Pressione Ctrl+C para encerrar.");
        System.out.println("============================================================");
    }

    private static void runCliDemo(OrderService service) {
        System.out.println("=== DEMONSTRAÇÃO END-TO-END: ORDERFLOW ===");
        Customer customer = new Customer("CUST-01", "Marina Silva", "marina@email.com", "123.456.789-01");
        Address address = new Address("Av. Paulista, 1000", "São Paulo", "SP", "01310-100", Region.SUDESTE);

        Order order1 = service.createOrder(new CreateOrderCommand(
                customer,
                address,
                null,
                List.of(
                        new OrderItem("PRD-01", "Teclado Mecânico", new BigDecimal("489.90"), 1, new BigDecimal("0.85")),
                        new OrderItem("PRD-04", "Livro GoF", new BigDecimal("139.90"), 2, new BigDecimal("0.90"))
                ),
                ShippingType.SEDEX,
                "BLACK20",
                true,
                "Parabéns pela conquista!",
                "Entregar em horário comercial"
        ));

        System.out.printf("1) [Builder + Strategy] Pedido %s criado | Subtotal: R$ %.2f | Desconto: -R$ %.2f (%s) | Frete: R$ %.2f (%s) | Total: R$ %.2f%n",
                order1.getId(),
                order1.getItemsSubtotal(),
                order1.getDiscountQuote().amount(),
                order1.getDiscountQuote().description(),
                order1.getShippingQuote().cost(),
                order1.getShippingQuote().description(),
                order1.getTotalAmount()
        );

        PaymentResult pay1 = service.payOrder(order1.getId(), PaymentMethod.STRIPE_CARD, "tok_visa_4242");
        System.out.printf("2) [Adapter - Stripe] Aprovado: %s | Transação: %s | %s%n",
                pay1.approved(), pay1.transactionId(), pay1.message());

        Order shipped = service.shipOrder(order1.getId());
        System.out.printf("3) Pedido %s atualizado para %s%n", shipped.getId(), shipped.getStatus());

        Order order2 = service.createOrder(new CreateOrderCommand(
                customer,
                new Address("Rua das Flores, 50", "Recife", "PE", "50010-000", Region.NORDESTE),
                null,
                List.of(new OrderItem("PRD-05", "Suporte Notebook", new BigDecimal("119.00"), 3, new BigDecimal("1.10"))),
                ShippingType.PAC,
                "VOLUME",
                false,
                null,
                null
        ));

        PaymentResult pay2 = service.payOrder(order2.getId(), PaymentMethod.MERCADO_PAGO_PIX, null);
        System.out.printf("4) [Adapter - MercadoPago Pix] Pedido %s | Aprovado: %s | Transação: %s%n",
                order2.getId(), pay2.approved(), pay2.transactionId());

        Order cancelled = service.cancelOrder(order2.getId(), "Cliente optou por outro modelo");
        System.out.printf("5) [Adapter - Estorno Automático] Pedido %s cancelado | Estorno: %s%n",
                cancelled.getId(), cancelled.getRefundTransactionId());
    }
}
