package com.example.agent;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class PersistentChatMemoryStore implements ChatMemoryStore {

    private final Path filePath;
    private final Gson gson = new Gson();
    private final Type mapType = new TypeToken<Map<String, String>>() {
    }.getType();

    public PersistentChatMemoryStore(String folder, String fileName) {
        this.filePath = Paths.get(folder, fileName);
        try {
            Files.createDirectories(filePath.getParent());
        } catch (IOException e) {
            System.err.println("Failed to create memory directory: " + e.getMessage());
        }
    }

    private synchronized Map<String, String> loadAll() {
        if (!Files.exists(filePath)) {
            return new HashMap<>();
        }
        try {
            String content = new String(Files.readAllBytes(filePath)).trim();
            if (content.isEmpty())
                return new HashMap<>();

            // Extra robust check for old format (List instead of Map)
            if (content.startsWith("[")) {
                System.out.println("[System] Legacy data detected. Migrating to new session format...");
                Map<String, String> migrated = new HashMap<>();
                migrated.put("default", content);
                saveAll(migrated);
                return migrated;
            }

            Map<String, String> map = gson.fromJson(content, mapType);
            return (map != null) ? map : new HashMap<>();
        } catch (Exception e) {
            System.err.println(
                    "[System] Chat history file is corrupted. Wiping and starting fresh. Reason: " + e.getMessage());
            return new HashMap<>();
        }
    }

    private synchronized void saveAll(Map<String, String> map) {
        try {
            String json = gson.toJson(map);
            Files.write(filePath, json.getBytes());
        } catch (IOException e) {
            System.err.println("Failed to save chat history: " + e.getMessage());
        }
    }

    @Override
    public synchronized List<ChatMessage> getMessages(Object memoryId) {
        String id = String.valueOf(memoryId);
        Map<String, String> all = loadAll();
        String json = all.get(id);
        if (json == null)
            return new ArrayList<>();
        try {
            return ChatMessageDeserializer.messagesFromJson(json);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Override
    public synchronized void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String id = String.valueOf(memoryId);
        String json = ChatMessageSerializer.messagesToJson(messages);
        Map<String, String> all = loadAll();
        all.put(id, json);
        saveAll(all);
    }

    @Override
    public synchronized void deleteMessages(Object memoryId) {
        String id = String.valueOf(memoryId);
        Map<String, String> all = loadAll();
        all.remove(id);
        saveAll(all);
    }

    public synchronized Set<String> getChatIds() {
        return loadAll().keySet();
    }
}
