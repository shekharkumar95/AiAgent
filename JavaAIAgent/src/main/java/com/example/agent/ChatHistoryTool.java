package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.util.Set;
import java.util.stream.Collectors;

public class ChatHistoryTool {

    private final PersistentChatMemoryStore memoryStore;

    public ChatHistoryTool(PersistentChatMemoryStore memoryStore) {
        this.memoryStore = memoryStore;
    }

    @Tool("Searches through all previous chat sessions for information discussed earlier. Use this if the user refers to something said in a different chat.")
    public String searchPastConversations(String query) {
        Set<String> chatIds = memoryStore.getChatIds();
        if (chatIds.isEmpty()) {
            return "No previous chat history found.";
        }

        StringBuilder results = new StringBuilder("Search results from past conversations:\n");
        boolean found = false;

        for (String id : chatIds) {
            @SuppressWarnings("removal")
            String history = memoryStore.getMessages(id).stream()
                    .map(m -> m.type().name() + ": " + m.text())
                    .collect(Collectors.joining("\n"));

            if (history.toLowerCase().contains(query.toLowerCase())) {
                results.append("--- Conversation [").append(id).append("] ---\n")
                        .append(history).append("\n\n");
                found = true;
            }
        }

        return found ? results.toString() : "I couldn't find any mention of '" + query + "' in past conversations.";
    }
}
