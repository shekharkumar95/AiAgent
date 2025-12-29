package com.example.agent;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.langchain4j.data.message.ChatMessage;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

public class WebServer {

    private final AgentService agentService;
    private final Gson gson = new Gson();

    public WebServer(AgentService agentService) {
        this.agentService = agentService;
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", new StaticFileHandler());
        server.createContext("/chat", new ChatHandler());
        server.createContext("/chats", new ListChatsHandler());
        server.createContext("/history", new GetHistoryHandler());
        server.createContext("/voice", new VoiceToggleHandler());
        server.createContext("/clear", new ClearHandler());
        server.createContext("/auth/check", new AuthCheckHandler());
        server.createContext("/auth/save", new AuthSaveHandler());
        server.createContext("/train-file", new TrainFileHandler());

        server.setExecutor(null);
        server.start();
        System.out.println("[Web] Server started at http://localhost:" + port);
    }

    class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/"))
                path = "/index.html";

            Path filePath = Paths.get("web", path.substring(1));
            if (Files.exists(filePath)) {
                byte[] content = Files.readAllBytes(filePath);
                String contentType = getContentType(path);
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, content.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(content);
                }
            } else {
                String response = "404 Not Found";
                exchange.sendResponseHeaders(404, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes());
                }
            }
        }

        private String getContentType(String path) {
            if (path.endsWith(".html"))
                return "text/html";
            if (path.endsWith(".css"))
                return "text/css";
            if (path.endsWith(".js"))
                return "application/javascript";
            return "text/plain";
        }
    }

    class AuthCheckHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }
            JsonObject req = gson.fromJson(body, JsonObject.class);
            String id = req.get("id").getAsString();

            UserStore.UserProfile user = agentService.getUserStore().getUser(id);
            JsonObject res = new JsonObject();
            if (user != null) {
                res.addProperty("status", "exists");
                res.add("user", gson.toJsonTree(user));
            } else {
                res.addProperty("status", "new");
            }

            byte[] b = gson.toJson(res).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, b.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(b);
            }
        }
    }

    class AuthSaveHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }
            UserStore.UserProfile profile = gson.fromJson(body, UserStore.UserProfile.class);
            agentService.getUserStore().save(profile);

            exchange.sendResponseHeaders(200, -1);
        }
    }

    class ChatHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }

            JsonObject jsonRequest = gson.fromJson(body, JsonObject.class);
            String userMessage = jsonRequest.get("message").getAsString();
            String userId = jsonRequest.get("userId").getAsString();
            String chatId = jsonRequest.has("chatId") ? jsonRequest.get("chatId").getAsString() : "default";

            String scopedChatId = userId + "_" + chatId;
            try {
                String aiResponse = agentService.chat(scopedChatId, userId, userMessage);

                JsonObject jsonResponse = new JsonObject();
                jsonResponse.addProperty("reply", aiResponse);

                byte[] responseBytes = gson.toJson(jsonResponse).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, responseBytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(responseBytes);
                }
            } catch (Exception e) {
                e.printStackTrace();
                JsonObject err = new JsonObject();
                err.addProperty("reply", "Error: " + e.getMessage());
                byte[] b = gson.toJson(err).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, b.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(b);
                }
            }
        }
    }

    class ListChatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String query = exchange.getRequestURI().getQuery();
            String userId = "";
            if (query != null && query.startsWith("userId="))
                userId = query.substring(7);

            final String prefix = userId + "_";
            JsonArray arr = new JsonArray();
            agentService.getMemoryStore().getChatIds().stream()
                    .filter(id -> id.startsWith(prefix))
                    .map(id -> id.substring(prefix.length()))
                    .forEach(arr::add);

            byte[] b = gson.toJson(arr).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, b.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(b);
            }
        }
    }

    class GetHistoryHandler implements HttpHandler {
        @SuppressWarnings("removal")
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String query = exchange.getRequestURI().getQuery();
            String userId = "";
            String chatId = "";
            if (query != null) {
                for (String p : query.split("&")) {
                    if (p.startsWith("userId="))
                        userId = p.substring(7);
                    if (p.startsWith("chatId="))
                        chatId = p.substring(7);
                }
            }

            String scopedChatId = userId + "_" + chatId;
            List<ChatMessage> messages = agentService.getMemoryStore().getMessages(scopedChatId);
            JsonArray arr = new JsonArray();
            for (ChatMessage m : messages) {
                JsonObject obj = new JsonObject();
                obj.addProperty("sender", m.type().name().toLowerCase().equals("user") ? "user" : "ai");
                obj.addProperty("text", m.text());
                arr.add(obj);
            }

            byte[] b = gson.toJson(arr).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, b.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(b);
            }
        }
    }

    class VoiceToggleHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }
            JsonObject jsonRequest = gson.fromJson(body, JsonObject.class);
            agentService.getVoiceService().setEnabled(jsonRequest.get("enabled").getAsBoolean());
            exchange.sendResponseHeaders(200, -1);
        }
    }

    class ClearHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }
            JsonObject jsonRequest = gson.fromJson(body, JsonObject.class);
            String userId = jsonRequest.get("userId").getAsString();
            String chatId = jsonRequest.get("chatId").getAsString();
            agentService.clearHistory(userId + "_" + chatId);
            exchange.sendResponseHeaders(200, -1);
        }
    }

    class TrainFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                body = reader.lines().collect(Collectors.joining("\n"));
            }
            JsonObject req = gson.fromJson(body, JsonObject.class);
            String fileName = req.get("fileName").getAsString();
            String content = req.get("content").getAsString();

            if (content == null || content.trim().isEmpty()) {
                sendError(exchange, "File content is empty.");
                return;
            }

            try {
                // Instead of chatting, we ingest the document into the vector store
                // This handles large files by chunking them and avoids token limits
                agentService.trainDocument(fileName, content);

                JsonObject res = new JsonObject();
                res.addProperty("status", "success");
                res.addProperty("reply",
                        "Document '" + fileName + "' has been indexed and learned by the AI Agent using RAG.");

                byte[] b = gson.toJson(res).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, b.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(b);
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendError(exchange, "Failed to index document: " + e.getMessage());
            }
        }

        private void sendError(HttpExchange exchange, String message) throws IOException {
            JsonObject res = new JsonObject();
            res.addProperty("status", "error");
            res.addProperty("message", message);
            byte[] b = gson.toJson(res).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(400, b.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(b);
            }
        }
    }
}
