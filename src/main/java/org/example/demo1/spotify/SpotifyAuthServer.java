package org.example.demo1.spotify;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

public class SpotifyAuthServer {
    private HttpServer server;
    private final CompletableFuture<String> codeFuture = new CompletableFuture<>();

    public SpotifyAuthServer(int port, String callbackPath) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext(callbackPath, this::handle);
        server.setExecutor(null);
    }

    private void handle(HttpExchange exchange) {
        try {
            String query = exchange.getRequestURI().getQuery();
            String response = "<html><body><h2>You can close this window — return to the app.</h2></body></html>";
            exchange.sendResponseHeaders(200, response.getBytes().length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }

            if (query != null && query.contains("code=")) {
                String code = null;
                for (String part : query.split("&")) {
                    if (part.startsWith("code=")) {
                        code = part.substring(5);
                        break;
                    }
                }
                if (code != null) codeFuture.complete(code);
            } else if (query != null && query.contains("error=")) {
                codeFuture.completeExceptionally(new RuntimeException("Auth error: " + query));
            }
        } catch (IOException ex) {
            codeFuture.completeExceptionally(ex);
        } finally {
            stop();
        }
    }

    public String waitForCode() throws Exception {
        return codeFuture.get();
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }
}
