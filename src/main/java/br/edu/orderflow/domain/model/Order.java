package br.edu.orderflow.domain.model;

import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.strategy.DiscountQuote;
import br.edu.orderflow.domain.strategy.DiscountStrategy;
import br.edu.orderflow.domain.strategy.NoDiscountStrategy;
import br.edu.orderflow.domain.strategy.ShippingQuote;
import br.edu.orderflow.domain.strategy.ShippingStrategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Raiz de Agregado: Order (Pedido).
 *
 * [PADRÃO CRIACIONAL: BUILDER] (classe interna estática Order.Builder).
 * Resolve a construção complexa de pedidos com múltiplos parâmetros obrigatórios e opcionais
 * (embrulho para presente, mensagem condicional, instruções de entrega, endereço de cobrança,
 * estratégias de frete e desconto), garantindo invariantes de domínio de forma atômica em build()
 * e evitando construtores telescópicos ou estados parcialmente inicializados.
 */
public class Order {

    public static final BigDecimal GIFT_WRAP_FEE = new BigDecimal("14.90");

    private final String id;
    private final Customer customer;
    private final Address shippingAddress;
    private final Address billingAddress;
    private final List<OrderItem> items;
    private final ShippingType shippingType;
    private final ShippingQuote shippingQuote;
    private final DiscountQuote discountQuote;
    private final boolean giftWrap;
    private final String giftMessage;
    private final String deliveryNotes;
    private final String couponCode;
    private final BigDecimal itemsSubtotal;
    private final BigDecimal giftWrapCost;
    private final BigDecimal totalAmount;
    private final Instant createdAt;

    private OrderStatus status;
    private PaymentMethod paymentMethod;
    private String paymentProvider;
    private String paymentTransactionId;
    private String refundTransactionId;
    private final List<OrderEvent> history;

    // [PADRÃO CRIACIONAL: BUILDER] Construtor privado acessível apenas pelo Order.Builder (evita estados inconsistentes)
    private Order(Builder builder) {
        this.id = builder.id;
        this.customer = builder.customer;
        this.shippingAddress = builder.shippingAddress;
        this.billingAddress = builder.billingAddress != null ? builder.billingAddress : builder.shippingAddress;
        this.items = List.copyOf(builder.items);
        this.shippingType = builder.shippingStrategy.type();
        this.giftWrap = builder.giftWrap;
        this.giftMessage = builder.giftMessage;
        this.deliveryNotes = builder.deliveryNotes;
        this.couponCode = builder.couponCode;
        this.createdAt = Instant.now();

        this.itemsSubtotal = this.items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // [PADRÃO COMPORTAMENTAL: STRATEGY] Executa a estratégia de desconto e a estratégia de frete injetadas no Builder
        this.discountQuote = builder.discountStrategy.calculateDiscount(this.itemsSubtotal, this.items);
        this.shippingQuote = builder.shippingStrategy.calculate(this.items, this.shippingAddress, this.itemsSubtotal);
        this.giftWrapCost = this.giftWrap ? GIFT_WRAP_FEE : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal computedTotal = this.itemsSubtotal
                .subtract(this.discountQuote.amount())
                .add(this.shippingQuote.cost())
                .add(this.giftWrapCost)
                .setScale(2, RoundingMode.HALF_UP);

        if (computedTotal.compareTo(BigDecimal.ZERO) < 0) {
            computedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        this.totalAmount = computedTotal;

        this.status = OrderStatus.CREATED;
        this.history = new ArrayList<>();
        this.history.add(OrderEvent.now(
                OrderStatus.CREATED,
                String.format("Pedido criado com %d item(ns). Total: R$ %.2f (%s).",
                        this.items.size(), this.totalAmount, this.shippingQuote.description())
        ));
    }

    // [PADRÃO CRIACIONAL: BUILDER] Ponto de entrada estático para iniciar a construção fluente de Order
    public static Builder builder() {
        return new Builder();
    }

    public void markAsPaid(PaymentMethod method, String providerName, String transactionId) {
        if (this.status != OrderStatus.CREATED && this.status != OrderStatus.PAYMENT_FAILED) {
            throw new DomainException("Pedido no status " + this.status + " não pode ser pago.");
        }
        this.status = OrderStatus.PAID;
        this.paymentMethod = method;
        this.paymentProvider = providerName;
        this.paymentTransactionId = transactionId;
        this.history.add(OrderEvent.now(
                OrderStatus.PAID,
                String.format("Pagamento aprovado via %s (%s). Transação: %s", method, providerName, transactionId)
        ));
    }

    public void markPaymentFailed(PaymentMethod method, String providerName, String reason) {
        if (this.status != OrderStatus.CREATED && this.status != OrderStatus.PAYMENT_FAILED) {
            throw new DomainException("Não é possível registrar falha de pagamento no status " + this.status + ".");
        }
        this.status = OrderStatus.PAYMENT_FAILED;
        this.paymentMethod = method;
        this.paymentProvider = providerName;
        this.history.add(OrderEvent.now(
                OrderStatus.PAYMENT_FAILED,
                String.format("Pagamento recusado via %s (%s): %s", method, providerName, reason)
        ));
    }

    public void markAsShipped(String trackingCode) {
        if (this.status != OrderStatus.PAID) {
            throw new DomainException("Apenas pedidos pagos podem ser enviados. Status atual: " + this.status);
        }
        this.status = OrderStatus.SHIPPED;
        this.history.add(OrderEvent.now(
                OrderStatus.SHIPPED,
                "Pedido despachado (" + this.shippingType + "). Código de rastreio: " + trackingCode
        ));
    }

    public void cancel(String reason, String refundId) {
        if (this.status == OrderStatus.SHIPPED) {
            throw new DomainException("Pedidos já despachados não podem ser cancelados diretamente.");
        }
        if (this.status == OrderStatus.CANCELLED) {
            throw new DomainException("Pedido já está cancelado.");
        }
        this.status = OrderStatus.CANCELLED;
        this.refundTransactionId = refundId;
        String refundMsg = refundId != null ? " Estorno realizado: " + refundId : "";
        this.history.add(OrderEvent.now(
                OrderStatus.CANCELLED,
                "Pedido cancelado. Motivo: " + reason + "." + refundMsg
        ));
    }

    public String getId() { return id; }
    public Customer getCustomer() { return customer; }
    public Address getShippingAddress() { return shippingAddress; }
    public Address getBillingAddress() { return billingAddress; }
    public List<OrderItem> getItems() { return items; }
    public ShippingType getShippingType() { return shippingType; }
    public ShippingQuote getShippingQuote() { return shippingQuote; }
    public DiscountQuote getDiscountQuote() { return discountQuote; }
    public boolean isGiftWrap() { return giftWrap; }
    public String getGiftMessage() { return giftMessage; }
    public String getDeliveryNotes() { return deliveryNotes; }
    public String getCouponCode() { return couponCode; }
    public BigDecimal getItemsSubtotal() { return itemsSubtotal; }
    public BigDecimal getGiftWrapCost() { return giftWrapCost; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public OrderStatus getStatus() { return status; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getPaymentProvider() { return paymentProvider; }
    public String getPaymentTransactionId() { return paymentTransactionId; }
    public String getRefundTransactionId() { return refundTransactionId; }
    public List<OrderEvent> getHistory() { return Collections.unmodifiableList(history); }

    /**
     * [PADRÃO CRIACIONAL: BUILDER]
     * Builder fluente com validação atômica de invariantes de domínio no método build().
     */
    public static final class Builder {
        private String id = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        private Customer customer;
        private Address shippingAddress;
        private Address billingAddress;
        private final List<OrderItem> items = new ArrayList<>();
        // [PADRÃO COMPORTAMENTAL: STRATEGY] Referências às estratégias de frete e desconto usadas na criação do pedido
        private ShippingStrategy shippingStrategy;
        private DiscountStrategy discountStrategy = new NoDiscountStrategy();
        private boolean giftWrap = false;
        private String giftMessage;
        private String deliveryNotes;
        private String couponCode;

        private Builder() {
        }

        public Builder id(String id) {
            if (id != null && !id.isBlank()) {
                this.id = id.trim();
            }
            return this;
        }

        public Builder customer(Customer customer) {
            this.customer = customer;
            return this;
        }

        public Builder shippingAddress(Address shippingAddress) {
            this.shippingAddress = shippingAddress;
            return this;
        }

        public Builder billingAddress(Address billingAddress) {
            this.billingAddress = billingAddress;
            return this;
        }

        public Builder addItem(OrderItem item) {
            if (item == null) {
                throw new DomainException("Item do pedido não pode ser nulo.");
            }
            this.items.add(item);
            return this;
        }

        public Builder items(List<OrderItem> items) {
            if (items != null) {
                items.forEach(this::addItem);
            }
            return this;
        }

        public Builder shippingStrategy(ShippingStrategy shippingStrategy) {
            this.shippingStrategy = shippingStrategy;
            return this;
        }

        public Builder discountStrategy(DiscountStrategy discountStrategy, String couponCode) {
            if (discountStrategy != null) {
                this.discountStrategy = discountStrategy;
            }
            this.couponCode = couponCode;
            return this;
        }

        public Builder withGiftWrap(String giftMessage) {
            this.giftWrap = true;
            this.giftMessage = giftMessage != null && !giftMessage.isBlank() ? giftMessage.trim() : null;
            return this;
        }

        public Builder giftMessageOnlyForValidation(boolean giftWrap, String giftMessage) {
            this.giftWrap = giftWrap;
            this.giftMessage = giftMessage != null && !giftMessage.isBlank() ? giftMessage.trim() : null;
            return this;
        }

        public Builder deliveryNotes(String deliveryNotes) {
            this.deliveryNotes = deliveryNotes != null && !deliveryNotes.isBlank() ? deliveryNotes.trim() : null;
            return this;
        }

        // [PADRÃO CRIACIONAL: BUILDER] Validação atômica das regras de domínio antes de instanciar Order
        public Order build() {
            if (customer == null) {
                throw new DomainException("Pedido não pode ser criado sem um cliente.");
            }
            if (shippingAddress == null) {
                throw new DomainException("Pedido não pode ser criado sem endereço de entrega.");
            }
            if (items.isEmpty()) {
                throw new DomainException("Pedido deve conter pelo menos 1 item.");
            }
            if (shippingStrategy == null) {
                throw new DomainException("Estratégia de frete é obrigatória.");
            }
            if (!giftWrap && giftMessage != null) {
                throw new DomainException("Mensagem de presente só pode ser informada quando o embrulho para presente está ativado.");
            }
            if (giftMessage != null && giftMessage.length() > 160) {
                throw new DomainException("Mensagem de presente deve ter no máximo 160 caracteres.");
            }
            return new Order(this);
        }
    }
}
