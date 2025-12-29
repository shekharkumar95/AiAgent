package com.example.agent;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public class UserStore {
    private final Path filePath;
    private final Gson gson = new Gson();
    private Map<String, UserProfile> users = new HashMap<>();

    public static class UserProfile {
        public String id; // email or phone
        public String name;
        public String type; // google or mobile
        public String groupId; // group identifier
        public String additionalDetails;
    }

    public UserStore(String folder, String fileName) {
        this.filePath = Paths.get(folder, fileName);
        load();
    }

    private synchronized void load() {
        if (!Files.exists(filePath))
            return;
        try {
            String json = new String(Files.readAllBytes(filePath));
            users = gson.fromJson(json, new TypeToken<Map<String, UserProfile>>() {
            }.getType());
            if (users == null)
                users = new HashMap<>();
        } catch (IOException e) {
            System.err.println("Failed to load users: " + e.getMessage());
        }
    }

    public synchronized void save(UserProfile user) {
        users.put(user.id, user);
        try {
            Files.createDirectories(filePath.getParent());
            Files.write(filePath, gson.toJson(users).getBytes());
        } catch (IOException e) {
            System.err.println("Failed to save users: " + e.getMessage());
        }
    }

    public synchronized UserProfile getUser(String id) {
        return users.get(id);
    }
}
