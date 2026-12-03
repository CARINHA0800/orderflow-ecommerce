package br.edu.orderflow;

import br.edu.orderflow.application.OrderService;
import br.edu.orderflow.presentation.http.JsonUtil;
import br.edu.orderflow.presentation.http.OrderController;
import br.edu.orderflow.presentation.http.OrderHttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OrderHttpApiTest {

    private OrderHttpServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        OrderService service = Main.createApplicationService();
        server = new OrderHttpServer(0, new OrderController(service));
        server.start();
        baseUrl = "http://localhost:" + server.getPort();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void deveCriarPagarEConsultarPedidoViaApiRest() throws Exception {
        // 1. Health check
        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, health.statusCode());
        assertTrue(health.body().contains("OrderFlow API"));

        // 2. Criar pedido via POST /api/orders
        String createBody = """
                {
                  "customer": {"id":"C1","name":"Pedro Alves","email":"pedro@email.com","cpf":"11122233344"},
                  "shippingAddress": {"street":"Rua X, 99","city":"Belo Horizonte","state":"MG","zipCode":"30110000","region":"SUDESTE"},
                  "items": [
                    {"productId":"PRD-01","name":"Teclado","unitPrice":300.00,"quantity":1,"weightKg":0.85}
                  ],
                  "shippingType": "PAC",
                  "couponCode": "WELCOME10",
                  "giftWrap": true,
                  "giftMessage": "Aproveite!"
                }
                """;
        HttpResponse<String> created = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/orders"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(createBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(201, created.statusCode());
        Map<String, Object> orderJson = JsonUtil.parseObject(created.body());
        String orderId = (String) orderJson.get("id");
        assertNotNull(orderId);
        assertEquals("CREATED", orderJson.get("status"));

        // 3. Pagar pedido via POST /api/orders/{id}/pay (PayPal Adapter)
        String payBody = """
                {"paymentMethod": "PAYPAL", "paymentCredential": "pedro@email.com"}
                """;
        HttpResponse<String> paid = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/orders/" + orderId + "/pay"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, paid.statusCode());
        assertTrue(paid.body().contains("PAYID-"));
        assertTrue(paid.body().contains("\"status\":\"PAID\""));

        // 4. Validar erro de domínio (400) quando giftMessage é enviada sem giftWrap
        String invalidBody = createBody.replace("\"giftWrap\": true", "\"giftWrap\": false");
        HttpResponse<String> badReq = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/orders"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(invalidBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(400, badReq.statusCode());
        assertTrue(badReq.body().contains("embrulho para presente"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void deveServirCatalogoComImagensEAssetsEstaticos() throws Exception {
        HttpResponse<String> catalogRes = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/catalog")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, catalogRes.statusCode());
        Map<String, Object> catalog = JsonUtil.parseObject(catalogRes.body());
        java.util.List<Map<String, Object>> products = (java.util.List<Map<String, Object>>) catalog.get("products");
        assertNotNull(products);
        assertEquals(5, products.size());

        for (Map<String, Object> product : products) {
            String imageUrl = (String) product.get("imageUrl");
            assertNotNull(imageUrl);
            assertTrue(imageUrl.startsWith("/images/prd-"));

            HttpResponse<byte[]> imgRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + imageUrl)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray()
            );
            assertEquals(200, imgRes.statusCode(), "Imagem deveria ser servida: " + imageUrl);
            assertEquals("image/jpeg", imgRes.headers().firstValue("Content-Type").orElse(""));
            assertTrue(imgRes.body().length > 1000, "Imagem não deveria estar vazia: " + imageUrl);
        }

        HttpResponse<byte[]> notFound = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/images/inexistente.jpg")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray()
        );
        assertEquals(404, notFound.statusCode());
    }
}
