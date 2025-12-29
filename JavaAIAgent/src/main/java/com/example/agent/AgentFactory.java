package com.example.agent;

import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

public class AgentFactory {

    public static AgentService createService(String apiKey, String dataFolder) {
        Path embeddingPath = Paths.get(dataFolder, "embeddings.json");

        // 1. Embedding Model & Store
        EmbeddingModel embeddingModel = new AllMiniLmL6V2EmbeddingModel();
        InMemoryEmbeddingStore<TextSegment> embeddingStore;
        if (embeddingPath.toFile().exists()) {
            System.out.println("[System] Loading existing knowledge base...");
            embeddingStore = InMemoryEmbeddingStore.fromFile(embeddingPath);
        } else {
            embeddingStore = new InMemoryEmbeddingStore<>();
        }

        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .build();

        // 2. Chat Model (Strategy Selection)
        ChatLanguageModel chatModel = createChatModel(apiKey);

        // 3. RAG Setup
        ContentRetriever contentRetriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(2)
                .minScore(0.6)
                .build();

        // 4. Persistence
        PersistentChatMemoryStore memoryStore = new PersistentChatMemoryStore(dataFolder, "chat_history.json");
        UserStore userStore = new UserStore(dataFolder, "users.json");

        // 5. AI Agent Service
        AiAgent agent = AiServices.builder(AiAgent.class)
                .chatLanguageModel(chatModel)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .chatMemoryStore(memoryStore)
                        .id(memoryId)
                        .maxMessages(20)
                        .build())
                .contentRetriever(contentRetriever)
                .tools(new WebSearchTool(), new SystemTool(), new ChatHistoryTool(memoryStore),
                        new ImageGenerationTool(), new VisualizationTool(), new PythonExecutionTool(),
                        new FileGenerationTool())
                .build();

        VoiceService voiceService = new VoiceService();

        return new AgentService(agent, voiceService, memoryStore, userStore, ingestor, embeddingStore, embeddingPath);
    }

    private static ChatLanguageModel createChatModel(String apiKey) {
        if (apiKey.startsWith("sk-")) {
            System.out.println("[System] Detected OpenAI Key. Using gpt-4o-mini.");
            return OpenAiChatModel.builder()
                    .apiKey(apiKey)
                    .modelName("gpt-4o-mini")
                    .timeout(Duration.ofSeconds(60))
                    .build();
        } else if ("demo".equalsIgnoreCase(apiKey)) {
            System.out.println("[System] Using LangChain4j Demo Proxy (gpt-4o-mini).");
            return OpenAiChatModel.builder()
                    .apiKey(apiKey)
                    .baseUrl("http://langchain4j.dev/demo/openai/v1")
                    .modelName("gpt-4o-mini")
                    .timeout(Duration.ofSeconds(60))
                    .build();
        } else {
            System.out.println("[System] Detected Google Key (or other). Using Gemini 1.5 Flash.");
            return GoogleAiGeminiChatModel.builder()
                    .apiKey(apiKey)
                    .modelName("gemini-1.5-flash")
                    .timeout(Duration.ofSeconds(60))
                    .build();
        }
    }
}
