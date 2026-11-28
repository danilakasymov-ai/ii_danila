package ru.danila.companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.level.ServerLevel;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class DanilaAI {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static final String OLLAMA_URL = "http://127.0.0.1:11434/api/chat";
    private static final String MODEL = "qwen2.5:7b";

    public static void askAsync(String prompt, ServerLevel level, Consumer<String> callback) {
        CompletableFuture.runAsync(() -> {
            try {
                JsonObject systemMsg = new JsonObject();
                systemMsg.addProperty("role", "system");
                systemMsg.addProperty("content", "Ты Данила, верный напарник игрока в Minecraft. Отвечай коротко (1-2 предложения), по-дружески, на русском языке.");

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                userMsg.addProperty("content", prompt);

                JsonArray messages = new JsonArray();
                messages.add(systemMsg);
                messages.add(userMsg);

                JsonObject body = new JsonObject();
                body.addProperty("model", MODEL);
                body.add("messages", messages);
                body.addProperty("stream", false);

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(OLLAMA_URL))
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(30))
                        .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                        .build();

                HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
                String reply = json.getAsJsonObject("message").get("content").getAsString().trim();
                callback.accept(reply);
            } catch (Exception e) {
                DanilaCompanion.LOGGER.error("Ошибка запроса к Ollama: ", e);
                callback.accept("Не могу достучаться до Ollama. Проверь, запущена ли она!");
            }
        });
    }
}
