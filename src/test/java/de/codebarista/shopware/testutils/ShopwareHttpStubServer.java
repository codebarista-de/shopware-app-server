package de.codebarista.shopware.testutils;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Minimal HTTP server that stands in for a Shopware shop in tests.
 * <p>
 * Uses a real socket so that the complete HTTP client stack of the App Server
 * (request factory, redirect handling, buffering, error handling, interceptors) is exercised.
 */
public class ShopwareHttpStubServer implements AutoCloseable {

    public record RecordedRequest(String method, String path, Map<String, List<String>> headers, String body) {
        public String header(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase(name))
                    .map(e -> String.join(",", e.getValue()))
                    .findFirst()
                    .orElse(null);
        }
    }

    public record StubResponse(int status, String body, Map<String, String> headers) {
        public static StubResponse json(int status, String body) {
            return new StubResponse(status, body, Map.of("Content-Type", "application/json"));
        }

        public static StubResponse empty(int status) {
            return new StubResponse(status, null, Map.of());
        }

        public static StubResponse redirect(String location) {
            return new StubResponse(302, null, Map.of("Location", location));
        }
    }

    private final HttpServer server;
    private final List<RecordedRequest> requests = new CopyOnWriteArrayList<>();
    private final Map<String, StubResponse> responses = new ConcurrentHashMap<>();

    public ShopwareHttpStubServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = exchange.getRequestURI().getPath();
            requests.add(new RecordedRequest(exchange.getRequestMethod(), path,
                    Map.copyOf(exchange.getRequestHeaders()), body));

            StubResponse response = responses.getOrDefault(exchange.getRequestMethod() + " " + path,
                    StubResponse.json(404, "{\"errors\":[{\"detail\":\"not stubbed\"}]}"));
            response.headers().forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
            if (response.body() == null) {
                exchange.sendResponseHeaders(response.status(), -1);
            } else {
                byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(response.status(), bytes.length);
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
    }

    /**
     * @return base URL of the stub server, e.g. {@code http://127.0.0.1:54321}
     */
    public String baseUrl() {
        var address = server.getAddress();
        String host = address.getAddress() instanceof Inet6Address
                ? "[" + address.getAddress().getHostAddress() + "]"
                : address.getAddress().getHostAddress();
        return "http://" + host + ":" + address.getPort();
    }

    public void stub(String method, String path, StubResponse response) {
        responses.put(method + " " + path, response);
    }

    public List<RecordedRequest> requests() {
        return List.copyOf(requests);
    }

    public List<RecordedRequest> requests(String method, String path) {
        return requests.stream().filter(r -> r.method().equals(method) && r.path().equals(path)).toList();
    }

    public void reset() {
        requests.clear();
        responses.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
