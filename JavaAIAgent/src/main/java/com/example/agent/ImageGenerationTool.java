package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class ImageGenerationTool {

    @Tool("Generates a decorative or illustrative image based on a descriptive prompt. " +
            "Returns a markdown image link that will be rendered in the chat.")
    public String generateImage(String prompt) {
        System.out.println("[Agent] Generating image for: " + prompt);

        // Using Pollinations.ai
        // Add random seed to prevent caching
        long seed = System.currentTimeMillis() % 100000;

        String encodedPrompt = URLEncoder.encode(prompt, StandardCharsets.UTF_8);

        // Use 'flux' model for better quality, random seed for variety
        String dynamicUrl = "https://image.pollinations.ai/prompt/" + encodedPrompt
                + "?width=800&height=600&nologo=true&seed=" + seed + "&model=flux";

        return "I have generated this image for you based on your prompt: **" + prompt + "**\n\n" +
                "![Generated Image](" + dynamicUrl + ")\n\n" +
                "*(Powered by Pollinations.ai)*";
    }
}
