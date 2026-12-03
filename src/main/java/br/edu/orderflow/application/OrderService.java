package br.edu.orderflow.application;

import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.exception.OrderNotFoundException;
import br.edu.orderflow.domain.exception.PaymentProcessingException;
import br.edu.orderflow.domain.gateway.PaymentGateway;
import br.edu.orderflow.domain.gateway.PaymentRequest;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.gateway.RefundResult;
import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.Order;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.OrderStatus;
import br.edu.orderflow.domain.model.PaymentMethod;
import br.edu.orderflow.domain.model.ShippingType;
import br.edu.orderflow.domain.repository.OrderRepository;
import br.edu.orderflow.domain.strategy.DiscountQuote;
import br.edu.orderflow.domain.strategy.DiscountStrategy;
import br.edu.orderflow.domain.strategy.NoDiscountStrategy;
import br.edu.orderflow.domain.strategy.ShippingQuote;
import br.edu.orderflow.domain.strategy.ShippingStrategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Serviço de Aplicação (Orquestrador de Casos de Uso).
 *
 * Ponto de integração dos 3 padrões de projeto:
 * 1. BUILDER (Criacional): monta e valida pedidos complexos via Order.builder()
 * 2. STRATEGY (Comportamental): seleciona dinamicamente ShippingStrategy e DiscountStrategy
 * 3. ADAPTER (Estrutural): cobra e estorna pagamentos via interface uniforme PaymentGateway,
 *    sem qualquer dependência de SDKs externos (Stripe, MercadoPago, PayPal).
 */
public class OrderService {

    private final OrderRepository orderRepository;
    // [PADRÃO COMPORTAMENTAL: STRATEGY] Registro das estratégias de frete e desconto (Context)
    private final Map<ShippingType, ShippingStrategy> shippingStrategies;
    private final Map<String, DiscountStrategy> discountStrategies;
    // [PADRÃO ESTRUTURAL: ADAPTER] Registro dos gateways adaptados por meio da interface uniforme PaymentGateway (Client)
    private final Map<PaymentMethod, PaymentGateway> paymentGateways;

    public OrderService(
            OrderRepository orderRepository,
            Map<ShippingType, ShippingStrategy> shippingStrategies,
            Map<String, DiscountStrategy> discountStrategies,
            Map<PaymentMethod, PaymentGateway> paymentGateways
    ) {
        this.orderRepository = orderRepository;
        this.shippingStrategies = Map.copyOf(shippingStrategies);
        this.discountStrategies = Map.copyOf(discountStrategies);
        this.paymentGateways = Map.copyOf(paymentGateways);
    }

    public QuotePreview simulateQuote(
            List<OrderItem> items,
            Address destination,
            ShippingType shippingType,
            String couponCode,
            boolean giftWrap
    ) {
        if (items == null || items.isEmpty()) {
            throw new DomainException("Informe pelo menos um item para simular o orçamento.");
        }
        if (destination == null) {
            throw new DomainException("Endereço de destino é obrigatório para simulação.");
        }

        BigDecimal subtotal = items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // [PADRÃO COMPORTAMENTAL: STRATEGY] Resolução e execução dinâmica das estratégias de frete e desconto
        ShippingStrategy shippingStrategy = resolveShippingStrategy(shippingType);
        DiscountStrategy discountStrategy = resolveDiscountStrategy(couponCode);

        ShippingQuote shippingQuote = shippingStrategy.calculate(items, destination, subtotal);
        DiscountQuote discountQuote = discountStrategy.calculateDiscount(subtotal, items);
        BigDecimal giftCost = giftWrap ? Order.GIFT_WRAP_FEE : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal total = subtotal
                .subtract(discountQuote.amount())
                .add(shippingQuote.cost())
                .add(giftCost)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        return new QuotePreview(subtotal, shippingType, shippingQuote, discountQuote, giftCost, total);
    }

    public Order createOrder(CreateOrderCommand cmd) {
        // [PADRÃO COMPORTAMENTAL: STRATEGY] Seleciona em tempo de execução as estratégias de frete e desconto
        ShippingStrategy shippingStrategy = resolveShippingStrategy(cmd.shippingType());
        DiscountStrategy discountStrategy = resolveDiscountStrategy(cmd.couponCode());

        // [PADRÃO CRIACIONAL: BUILDER] Construção fluente e validação atômica do agregado Order
        Order.Builder builder = Order.builder()
                .customer(cmd.customer())
                .shippingAddress(cmd.shippingAddress())
                .billingAddress(cmd.billingAddress())
                .items(cmd.items())
                .shippingStrategy(shippingStrategy)
                .discountStrategy(discountStrategy, normalizeCode(cmd.couponCode()))
                .giftMessageOnlyForValidation(cmd.giftWrap(), cmd.giftMessage())
                .deliveryNotes(cmd.deliveryNotes());

        Order order = builder.build();
        return orderRepository.save(order);
    }

    public PaymentResult payOrder(String orderId, PaymentMethod method, String paymentCredential) {
        Order order = getOrder(orderId);
        // [PADRÃO ESTRUTURAL: ADAPTER] Obtém o Adapter (Stripe, MercadoPago ou PayPal) via interface Target PaymentGateway
        PaymentGateway gateway = resolvePaymentGateway(method);

        PaymentRequest request = new PaymentRequest(
                order.getId(),
                order.getTotalAmount(),
                order.getCustomer().email(),
                order.getCustomer().cpf(),
                paymentCredential
        );

        // [PADRÃO ESTRUTURAL: ADAPTER] Chamada uniforme ao gateway sem conhecer o SDK externo subjacente
        PaymentResult result = gateway.charge(request);
        if (result.approved()) {
            order.markAsPaid(method, result.providerName(), result.transactionId());
        } else {
            order.markPaymentFailed(method, result.providerName(), result.message());
        }
        orderRepository.save(order);
        return result;
    }

    public Order shipOrder(String orderId) {
        Order order = getOrder(orderId);
        String prefix = switch (order.getShippingType()) {
            case PAC -> "BR-PAC-";
            case SEDEX -> "BR-SDX-";
            case STORE_PICKUP -> "LOJA-";
        };
        String trackingCode = prefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        order.markAsShipped(trackingCode);
        return orderRepository.save(order);
    }

    public Order cancelOrder(String orderId, String reason) {
        Order order = getOrder(orderId);
        String cancelReason = (reason == null || reason.isBlank()) ? "Cancelamento solicitado pelo cliente" : reason.trim();

        String refundId = null;
        if (order.getStatus() == OrderStatus.PAID) {
            // [PADRÃO ESTRUTURAL: ADAPTER] Estorno polimórfico delegado ao Adapter correspondente via PaymentGateway
            PaymentGateway gateway = resolvePaymentGateway(order.getPaymentMethod());
            RefundResult refund = gateway.refund(order.getPaymentTransactionId(), order.getTotalAmount());
            if (!refund.refunded()) {
                throw new PaymentProcessingException("Falha ao estornar pagamento: " + refund.message());
            }
            refundId = refund.refundId();
        }

        order.cancel(cancelReason, refundId);
        return orderRepository.save(order);
    }

    public Order getOrder(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    public List<Order> listOrders() {
        return orderRepository.findAll();
    }

    public List<String> availableCoupons() {
        return discountStrategies.keySet().stream().sorted().toList();
    }

    // [PADRÃO COMPORTAMENTAL: STRATEGY] Seleção dinâmica da estratégia de frete
    private ShippingStrategy resolveShippingStrategy(ShippingType type) {
        if (type == null || !shippingStrategies.containsKey(type)) {
            throw new DomainException("Modalidade de frete não suportada: " + type);
        }
        return shippingStrategies.get(type);
    }

    // [PADRÃO COMPORTAMENTAL: STRATEGY] Seleção dinâmica da estratégia de desconto (com fallback NoDiscountStrategy)
    private DiscountStrategy resolveDiscountStrategy(String couponCode) {
        String normalized = normalizeCode(couponCode);
        if (normalized == null) {
            return new NoDiscountStrategy();
        }
        DiscountStrategy strategy = discountStrategies.get(normalized);
        if (strategy == null) {
            throw new DomainException("Cupom/política de desconto inválido: " + normalized
                    + ". Disponíveis: " + String.join(", ", availableCoupons()));
        }
        return strategy;
    }

    // [PADRÃO ESTRUTURAL: ADAPTER] Resolução do adaptador de pagamento a partir do método escolhido
    private PaymentGateway resolvePaymentGateway(PaymentMethod method) {
        if (method == null || !paymentGateways.containsKey(method)) {
            throw new DomainException("Método de pagamento não suportado: " + method);
        }
        return paymentGateways.get(method);
    }

    private String normalizeCode(String code) {
        return (code == null || code.isBlank()) ? null : code.trim().toUpperCase();
    }
}
