package com.example.agent;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import java.nio.file.Path;

/**
 * AgentService encapsulates all AI-related operations, providing a clean
 * interface
 * for both CLI and Web components.
 */
public class AgentService {
    private final AiAgent agent;
    private final VoiceService voiceService;
    private final PersistentChatMemoryStore memoryStore;
    private final UserStore userStore;
    private final EmbeddingStoreIngestor ingestor;
    private final InMemoryEmbeddingStore<TextSegment> embeddingStore;
    private final Path embeddingPath;

    public AgentService(AiAgent agent, VoiceService voiceService, PersistentChatMemoryStore memoryStore,
            UserStore userStore, EmbeddingStoreIngestor ingestor,
            InMemoryEmbeddingStore<TextSegment> embeddingStore, Path embeddingPath) {
        this.agent = agent;
        this.voiceService = voiceService;
        this.memoryStore = memoryStore;
        this.userStore = userStore;
        this.ingestor = ingestor;
        this.embeddingStore = embeddingStore;
        this.embeddingPath = embeddingPath;
    }

    public String chat(String memoryId, String userId, String message) {
        String contextPrompt = "";
        if (userId != null && !userId.isEmpty()) {
            UserStore.UserProfile user = userStore.getUser(userId);
            if (user != null) {
                contextPrompt = "(User context: Name is " + user.name + ". Info: " + user.additionalDetails + ") ";
            }
        }

        String response = agent.chat(memoryId, contextPrompt + message);
        voiceService.speak(response);
        return response;
    }

    public void train(String knowledge) {
        if (knowledge == null || knowledge.trim().isEmpty())
            return;
        ingestor.ingest(Document.from(knowledge));
        saveKnowledge();
    }

    public void trainDocument(String fileName, String content) {
        ingestor.ingest(Document.from(content));
        saveKnowledge();
    }

    public void saveKnowledge() {
        try {
            embeddingStore.serializeToFile(embeddingPath);
        } catch (Exception e) {
            System.err.println("[Error] Failed to save knowledge: " + e.getMessage());
        }
    }

    public void clearHistory(String memoryId) {
        memoryStore.deleteMessages(memoryId);
    }

    public AiAgent getAgent() {
        return agent;
    }

    public VoiceService getVoiceService() {
        return voiceService;
    }

    public PersistentChatMemoryStore getMemoryStore() {
        return memoryStore;
    }

    public UserStore getUserStore() {
        return userStore;
    }
}
