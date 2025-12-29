package com.example.agent;

import java.util.Scanner;
import java.io.IOException;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("=========================================");
        System.out.println("      JAVA AI AGENT WITH INTERNET       ");
        System.out.println("=========================================");
        System.out.println("To run this agent, you need an OpenAI API Key OR a Google Gemini API Key.");
        System.out.print("Enter API Key (Google keys start with 'AIza'): ");
        String apiKey = scanner.nextLine().trim();

        if (apiKey.isEmpty()) {
            System.out.println("API Key is required to proceed. Exiting.");
            scanner.close(); // Prevent resource leak
            return;
        }

        System.out.println("Initializing Agent... (This may take a moment to load embedding models)");

        // 1. Initialize Components via Factory
        String dataFolder = "agent_data";
        AgentService agentService = AgentFactory.createService(apiKey, dataFolder);

        // 2. Start Web Server
        try {
            WebServer webServer = new WebServer(agentService);
            webServer.start(8080);
        } catch (IOException e) {
            System.err.println("[WebError] Could not start web server: " + e.getMessage());
        }

        System.out.println("=== Agent Ready ===");
        System.out.println("Commands:");
        System.out.println("  /train <text>  : Add knowledge to the agent's brain manually.");
        System.out.println("  /reset         : Delete all learned knowledge and start fresh.");
        System.out.println("  /voice on/off  : Toggle voice (Disabled by default).");
        System.out.println("  /exit          : Quit.");
        System.out.println("  <question>     : Ask a question. If I don't know, I'll search and learn automatically.");
        System.out.println("  (Hint: If your keys fail, try typing 'demo' as the API key to use a free proxy.)");
        System.out.println(
                "  (Hint: If you see ??? instead of Hindi/Chinese, run 'chcp 65001' in your terminal before starting.)");
        System.out.println("=============================");

        while (true) {
            try {
                System.out.print("\nYou: ");
                if (!scanner.hasNextLine())
                    break;
                String input = scanner.nextLine();

                if (input.equalsIgnoreCase("/exit")) {
                    break;
                } else if (input.equalsIgnoreCase("/clear")) {
                    agentService.clearHistory("console");
                    System.out.println("[System] Chat memory cleared.");
                    continue;
                } else if (input.equalsIgnoreCase("/reset")) {
                    agentService.clearHistory("console");
                    // Knowledge base is shared, but we can't easily wipe it without a dedicated
                    // method
                    // For now, we'll explain to the user or add a method to AgentService
                    System.out.println(
                            "[System] Console chat history cleared. To fully wipe the knowledge base, please restart the app or delete 'agent_data/embeddings.json'.");
                    continue;
                } else if (input.equalsIgnoreCase("/voice off")
                        || input.toLowerCase().contains("disable voice assistant")) {
                    agentService.getVoiceService().setEnabled(false);
                    System.out.println("[System] Voice assistant disabled.");
                    continue;
                } else if (input.equalsIgnoreCase("/voice on")
                        || input.toLowerCase().contains("enable voice assistant")) {
                    agentService.getVoiceService().setEnabled(true);
                    System.out.println("[System] Voice assistant enabled.");
                    agentService.getVoiceService().speak("Voice assistant is now enabled.");
                    continue;
                } else if (input.startsWith("/train ")) {
                    String knowledge = input.substring(7).trim();
                    if (!knowledge.isEmpty()) {
                        agentService.train(knowledge);
                        System.out.println("[System] Training complete. I have learned this and saved it to my brain!");
                    } else {
                        System.out.println("[System] Training text cannot be empty.");
                    }
                } else {
                    try {
                        String response = agentService.chat("console", null, input);

                        // Handle Auto-Training from Internet
                        if (response.contains("[[LEARNED]]")) {
                            String[] parts = response.split("\\[\\[LEARNED\\]\\]");
                            String mainResponse = parts[0].trim();
                            String learnedFact = (parts.length > 1) ? parts[1].trim() : "";

                            System.out.println("Agent: " + mainResponse);

                            // Auto-train
                            if (!learnedFact.isEmpty()) {
                                agentService.train(learnedFact);
                                System.out.println(
                                        "\n[System] (Auto-Training) I verified this on the internet and saved it to my memory: "
                                                + learnedFact);
                            }
                        } else {
                            System.out.println("Agent: " + response);
                        }

                    } catch (Exception e) {
                        System.out.println("Error: " + e.getMessage());
                    }
                }
            } catch (Exception e) {
                System.out.println("Unexpected Error: " + e.getMessage());
                break;
            }
        }
        scanner.close(); // Prevent resource leak
    }
}
