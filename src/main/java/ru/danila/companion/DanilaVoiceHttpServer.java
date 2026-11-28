package ru.danila.companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class DanilaVoiceHttpServer {
    private final int port;
    private HttpServer server;

    public DanilaVoiceHttpServer(int port) {
        this.port = port;
    }

    public void start() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
            server.createContext("/voice", exchange -> {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                try {
                    JsonObject json = JsonParser.parseString(body).getAsJsonObject();
                    String playerSaid = json.has("player_said") ? json.get("player_said").getAsString() : "";
                    String reply = json.has("reply") ? json.get("reply").getAsString() : "";
                    DanilaCompanion.handleVoiceOrChatInteraction(playerSaid, reply);
                } catch (Exception e) {
                    DanilaCompanion.LOGGER.warn("Ошибка разбора JSON от voice_bridge: {}", e.getMessage());
                }

                byte[] ok = "{"status":"ok"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, ok.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(ok);
                }
            });
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
        } catch (IOException e) {
            DanilaCompanion.LOGGER.error("Не удалось запустить HTTP-сервер голоса на порту " + port, e);
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }
}
