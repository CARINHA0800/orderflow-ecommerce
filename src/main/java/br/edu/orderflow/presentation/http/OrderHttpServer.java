package br.edu.orderflow.presentation.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/**
 * Servidor HTTP nativo em Java 21 (com.sun.net.httpserver.HttpServer).
 * Serve a API REST em /api/* e o painel interativo de demonstração em /.
 */
public class OrderHttpServer {

    private final HttpServer server;
    private final int port;

    public OrderHttpServer(int port, OrderController controller) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.port = this.server.getAddress().getPort();
        this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());

        this.server.createContext("/api", controller::handleApi);
        this.server.createContext("/", this::handleStaticUi);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return port;
    }

    private void handleStaticUi(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }
        String rawPath = exchange.getRequestURI().getPath();
        String resourcePath;
        if (rawPath == null || rawPath.isBlank() || "/".equals(rawPath)) {
            resourcePath = "/static/index.html";
        } else {
            if (rawPath.contains("..") || rawPath.contains("\\")) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }
            resourcePath = "/static" + (rawPath.startsWith("/") ? rawPath : "/" + rawPath);
        }

        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is != null) {
                byte[] content = is.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", resolveContentType(resourcePath));
                if (resourcePath.startsWith("/static/images/")) {
                    exchange.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
                }
                exchange.sendResponseHeaders(200, content.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(content);
                }
                return;
            }
            if ("/static/index.html".equals(resourcePath)) {
                byte[] content = "<h1>OrderFlow API em execução</h1><p>Acesse /api/health</p>".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(200, content.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(content);
                }
                return;
            }
            exchange.sendResponseHeaders(404, -1);
        }
    }

    private String resolveContentType(String resourcePath) {
        String lower = resourcePath.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }
}
