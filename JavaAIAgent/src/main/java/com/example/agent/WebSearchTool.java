package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

public class WebSearchTool {

    @Tool("Searches the internet for information when the internal knowledge base is insufficient.")
    public String searchInternet(String query) {
        System.out.println("[Agent] Searching the internet for: " + query);
        try {
            // Using DuckDuckGo HTML version for simpler parsing and no API key requirement for demo
            String url = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            Document doc = Jsoup.connect(url).userAgent("Mozilla/5.0").get();

            Elements results = doc.select(".result__body");
            if (results.isEmpty()) {
                return "No results found on the internet.";
            }

            // Collect top 3 results
            return results.stream()
                    .limit(3)
                    .map(Element::text)
                    .collect(Collectors.joining("\n\n"));

        } catch (IOException e) {
            e.printStackTrace();
            return "Failed to search the internet: " + e.getMessage();
        }
    }
}
