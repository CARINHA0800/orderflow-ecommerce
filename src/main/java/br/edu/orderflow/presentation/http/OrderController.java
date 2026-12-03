package br.edu.orderflow.presentation.http;

import br.edu.orderflow.application.CreateOrderCommand;
import br.edu.orderflow.application.OrderService;
import br.edu.orderflow.application.QuotePreview;
import br.edu.orderflow.domain.exception.DomainException;
import br.edu.orderflow.domain.exception.OrderNotFoundException;
import br.edu.orderflow.domain.gateway.PaymentResult;
import br.edu.orderflow.domain.model.Address;
import br.edu.orderflow.domain.model.Customer;
import br.edu.orderflow.domain.model.Order;
import br.edu.orderflow.domain.model.OrderEvent;
import br.edu.orderflow.domain.model.OrderItem;
import br.edu.orderflow.domain.model.PaymentMethod;
import br.edu.orderflow.domain.model.Region;
import br.edu.orderflow.domain.model.ShippingType;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Controlador REST nativo para os endpoints de pedidos, orçamento e catálogo.
 */
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    public void handleApi(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);
        String method = exchange.getRequestMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        String path = exchange.getRequestURI().getPath();
        try {
            if ("GET".equals(method) && "/api/health".equals(path)) {
                sendJson(exchange, 200, Map.of(
                        "status", "UP",
                        "service", "OrderFlow API",
                        "patterns", List.of("Builder (Criacional)", "Adapter (Estrutural)", "Strategy (Comportamental)")
                ));
                return;
            }

            if ("GET".equals(method) && "/api/catalog".equals(path)) {
                sendJson(exchange, 200, buildCatalogResponse());
                return;
            }

            // [PADRÃO COMPORTAMENTAL: STRATEGY] Simulação de orçamento usando ShippingStrategy e DiscountStrategy
            if ("POST".equals(method) && "/api/orders/quote".equals(path)) {
                Map<String, Object> body = readJsonBody(exchange);
                List<OrderItem> items = parseItems(body.get("items"));
                Address destination = parseAddress(asMap(body.get("shippingAddress")));
                ShippingType shippingType = parseEnum(ShippingType.class, JsonUtil.getString(body, "shippingType"), "shippingType");
                String couponCode = JsonUtil.getString(body, "couponCode");
                boolean giftWrap = JsonUtil.getBoolean(body, "giftWrap", false);

                QuotePreview preview = orderService.simulateQuote(items, destination, shippingType, couponCode, giftWrap);
                sendJson(exchange, 200, toQuoteMap(preview));
                return;
            }

            if ("GET".equals(method) && "/api/orders".equals(path)) {
                List<Map<String, Object>> orders = orderService.listOrders().stream()
                        .map(this::toOrderMap)
                        .toList();
                sendJson(exchange, 200, Map.of("count", orders.size(), "orders", orders));
                return;
            }

            // [PADRÃO CRIACIONAL: BUILDER] + [PADRÃO COMPORTAMENTAL: STRATEGY] Criação do pedido via Order.Builder
            if ("POST".equals(method) && "/api/orders".equals(path)) {
                Map<String, Object> body = readJsonBody(exchange);
                CreateOrderCommand cmd = new CreateOrderCommand(
                        parseCustomer(asMap(body.get("customer"))),
                        parseAddress(asMap(body.get("shippingAddress"))),
                        body.get("billingAddress") != null ? parseAddress(asMap(body.get("billingAddress"))) : null,
                        parseItems(body.get("items")),
                        parseEnum(ShippingType.class, JsonUtil.getString(body, "shippingType"), "shippingType"),
                        JsonUtil.getString(body, "couponCode"),
                        JsonUtil.getBoolean(body, "giftWrap", false),
                        JsonUtil.getString(body, "giftMessage"),
                        JsonUtil.getString(body, "deliveryNotes")
                );
                Order created = orderService.createOrder(cmd);
                sendJson(exchange, 201, toOrderMap(created));
                return;
            }

            if (path.startsWith("/api/orders/")) {
                String remainder = path.substring("/api/orders/".length());
                String[] parts = remainder.split("/");
                String orderId = parts[0];

                if (parts.length == 1 && "GET".equals(method)) {
                    sendJson(exchange, 200, toOrderMap(orderService.getOrder(orderId)));
                    return;
                }
                // [PADRÃO ESTRUTURAL: ADAPTER] Processamento de pagamento via PaymentGateway adaptado
                if (parts.length == 2 && "POST".equals(method) && "pay".equals(parts[1])) {
                    Map<String, Object> body = readJsonBody(exchange);
                    PaymentMethod payMethod = parseEnum(PaymentMethod.class, JsonUtil.getString(body, "paymentMethod"), "paymentMethod");
                    String credential = JsonUtil.getString(body, "paymentCredential");
                    PaymentResult result = orderService.payOrder(orderId, payMethod, credential);

                    Map<String, Object> response = new LinkedHashMap<>();
                    response.put("paymentResult", toPaymentResultMap(result));
                    response.put("order", toOrderMap(orderService.getOrder(orderId)));
                    sendJson(exchange, result.approved() ? 200 : 422, response);
                    return;
                }
                if (parts.length == 2 && "POST".equals(method) && "ship".equals(parts[1])) {
                    Order shipped = orderService.shipOrder(orderId);
                    sendJson(exchange, 200, toOrderMap(shipped));
                    return;
                }
                // [PADRÃO ESTRUTURAL: ADAPTER] Cancelamento com estorno automático via PaymentGateway.refund()
                if (parts.length == 2 && "POST".equals(method) && "cancel".equals(parts[1])) {
                    Map<String, Object> body = readJsonBody(exchange);
                    String reason = JsonUtil.getString(body, "reason");
                    Order cancelled = orderService.cancelOrder(orderId, reason);
                    sendJson(exchange, 200, toOrderMap(cancelled));
                    return;
                }
            }

            sendJson(exchange, 404, Map.of("error", "Endpoint não encontrado: " + method + " " + path));
        } catch (OrderNotFoundException e) {
            sendJson(exchange, 404, Map.of("error", e.getMessage()));
        } catch (DomainException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of("error", "Erro interno: " + e.getMessage()));
        }
    }

    private Map<String, Object> buildCatalogResponse() {
        List<Map<String, Object>> products = List.of(
                buildProduct("PRD-01", "Teclado Mecânico Keychron K2", "Periféricos",
                        "Layout compacto 75%, switches táteis, Bluetooth 5.1 e retroiluminação RGB.",
                        489.90, 0.85, 4.9, 214, "Mais vendido", "/images/prd-01.jpg"),
                buildProduct("PRD-02", "Mouse Sem Fio Logitech MX Master 3S", "Periféricos",
                        "Sensor 8000 DPI, scroll eletromagnético MagSpeed e cliques silenciosos.",
                        549.00, 0.25, 4.9, 189, "Destaque", "/images/prd-02.jpg"),
                buildProduct("PRD-03", "Headset Studio Monitor", "Áudio",
                        "Drivers de 50mm com resposta neutra, espuma viscoelástica e isolamento acústico.",
                        249.50, 0.40, 4.7, 96, "Custo-benefício", "/images/prd-03.jpg"),
                buildProduct("PRD-04", "Livro: Padrões de Projetos (GoF)", "Livros Tech",
                        "Soluções reutilizáveis de software orientado a objetos — edição clássica capa dura.",
                        139.90, 0.90, 5.0, 412, "Clássico", "/images/prd-04.jpg"),
                buildProduct("PRD-05", "Suporte Ergonômico para Notebook", "Ergonomia",
                        "Alumínio anodizado com ajuste de altura e ângulo, base antiderrapante.",
                        119.00, 1.10, 4.8, 143, "Oferta", "/images/prd-05.jpg")
        );
        Map<String, Object> catalog = new LinkedHashMap<>();
        catalog.put("products", products);
        catalog.put("shippingTypes", List.of("PAC", "SEDEX", "STORE_PICKUP"));
        catalog.put("regions", List.of("SUDESTE", "SUL", "CENTRO_OESTE", "NORDESTE", "NORTE"));
        catalog.put("coupons", orderService.availableCoupons());
        catalog.put("paymentMethods", List.of("STRIPE_CARD", "MERCADO_PAGO_PIX", "PAYPAL"));
        catalog.put("giftWrapFee", Order.GIFT_WRAP_FEE);
        return catalog;
    }

    private Map<String, Object> buildProduct(
            String productId, String name, String category, String description,
            double unitPrice, double weightKg, double rating, int reviewsCount,
            String badge, String imageUrl) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("productId", productId);
        p.put("name", name);
        p.put("category", category);
        p.put("description", description);
        p.put("unitPrice", unitPrice);
        p.put("weightKg", weightKg);
        p.put("rating", rating);
        p.put("reviewsCount", reviewsCount);
        p.put("badge", badge);
        p.put("imageUrl", imageUrl);
        return p;
    }

    private Map<String, Object> toQuoteMap(QuotePreview q) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("itemsSubtotal", q.itemsSubtotal());
        map.put("shippingType", q.shippingType());
        map.put("shippingCost", q.shippingQuote().cost());
        map.put("estimatedBusinessDays", q.shippingQuote().estimatedBusinessDays());
        map.put("shippingDescription", q.shippingQuote().description());
        map.put("discountAmount", q.discountQuote().amount());
        map.put("discountDescription", q.discountQuote().description());
        map.put("giftWrapCost", q.giftWrapCost());
        map.put("estimatedTotal", q.estimatedTotal());
        return map;
    }

    private Map<String, Object> toPaymentResultMap(PaymentResult r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("approved", r.approved());
        map.put("transactionId", r.transactionId());
        map.put("providerName", r.providerName());
        map.put("message", r.message());
        return map;
    }

    private Map<String, Object> toOrderMap(Order order) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", order.getId());
        map.put("status", order.getStatus());
        map.put("createdAt", order.getCreatedAt());

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("id", order.getCustomer().id());
        customer.put("name", order.getCustomer().name());
        customer.put("email", order.getCustomer().email());
        customer.put("cpf", order.getCustomer().cpf());
        map.put("customer", customer);

        map.put("shippingAddress", toAddressMap(order.getShippingAddress()));
        map.put("billingAddress", toAddressMap(order.getBillingAddress()));

        List<Map<String, Object>> items = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            Map<String, Object> im = new LinkedHashMap<>();
            im.put("productId", item.productId());
            im.put("name", item.name());
            im.put("unitPrice", item.unitPrice());
            im.put("quantity", item.quantity());
            im.put("weightKg", item.weightKg());
            im.put("subtotal", item.subtotal());
            items.add(im);
        }
        map.put("items", items);

        map.put("shippingType", order.getShippingType());
        map.put("shippingCost", order.getShippingQuote().cost());
        map.put("estimatedBusinessDays", order.getShippingQuote().estimatedBusinessDays());
        map.put("shippingDescription", order.getShippingQuote().description());
        map.put("couponCode", order.getCouponCode());
        map.put("discountAmount", order.getDiscountQuote().amount());
        map.put("discountDescription", order.getDiscountQuote().description());
        map.put("giftWrap", order.isGiftWrap());
        map.put("giftMessage", order.getGiftMessage());
        map.put("giftWrapCost", order.getGiftWrapCost());
        map.put("deliveryNotes", order.getDeliveryNotes());
        map.put("itemsSubtotal", order.getItemsSubtotal());
        map.put("totalAmount", order.getTotalAmount());

        map.put("paymentMethod", order.getPaymentMethod());
        map.put("paymentProvider", order.getPaymentProvider());
        map.put("paymentTransactionId", order.getPaymentTransactionId());
        map.put("refundTransactionId", order.getRefundTransactionId());

        List<Map<String, Object>> history = new ArrayList<>();
        for (OrderEvent ev : order.getHistory()) {
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("status", ev.status());
            em.put("description", ev.description());
            em.put("occurredAt", ev.occurredAt());
            history.add(em);
        }
        map.put("history", history);
        return map;
    }

    private Map<String, Object> toAddressMap(Address address) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("street", address.street());
        map.put("city", address.city());
        map.put("state", address.state());
        map.put("zipCode", address.zipCode());
        map.put("region", address.region());
        return map;
    }

    private Customer parseCustomer(Map<String, Object> map) {
        if (map == null) throw new DomainException("Dados do cliente (customer) são obrigatórios.");
        return new Customer(
                JsonUtil.getString(map, "id"),
                JsonUtil.getString(map, "name"),
                JsonUtil.getString(map, "email"),
                JsonUtil.getString(map, "cpf")
        );
    }

    private Address parseAddress(Map<String, Object> map) {
        if (map == null) throw new DomainException("Endereço de entrega (shippingAddress) é obrigatório.");
        return new Address(
                JsonUtil.getString(map, "street"),
                JsonUtil.getString(map, "city"),
                JsonUtil.getString(map, "state"),
                JsonUtil.getString(map, "zipCode"),
                parseEnum(Region.class, JsonUtil.getString(map, "region"), "region")
        );
    }

    @SuppressWarnings("unchecked")
    private List<OrderItem> parseItems(Object raw) {
        if (!(raw instanceof List<?> list)) {
            throw new DomainException("Lista de itens (items) é obrigatória.");
        }
        List<OrderItem> items = new ArrayList<>();
        for (Object elem : list) {
            Map<String, Object> m = asMap(elem);
            items.add(new OrderItem(
                    JsonUtil.getString(m, "productId"),
                    JsonUtil.getString(m, "name"),
                    JsonUtil.getBigDecimal(m, "unitPrice"),
                    JsonUtil.getInt(m, "quantity"),
                    JsonUtil.getBigDecimal(m, "weightKg")
            ));
        }
        return items;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new DomainException("Estrutura JSON esperada: objeto.");
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumType, String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new DomainException("Campo obrigatório ausente: " + fieldName);
        }
        try {
            return Enum.valueOf(enumType, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new DomainException("Valor inválido para " + fieldName + ": " + value);
        }
    }

    private Map<String, Object> readJsonBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return JsonUtil.parseObject(raw);
        }
    }

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private void sendJson(HttpExchange exchange, int statusCode, Object payload) throws IOException {
        byte[] bytes = JsonUtil.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
