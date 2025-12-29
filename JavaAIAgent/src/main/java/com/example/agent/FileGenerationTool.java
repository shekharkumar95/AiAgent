package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

public class FileGenerationTool {

    @Tool("Creates a file with the specified name and content that the user can download. " +
            "Supports generating reports, code files, or data exports (e.g. 'report.html', 'data.csv'). " +
            "For PDF requests, generate an HTML file and ask the user to 'Print to PDF'. " +
            "Returns a download link.")
    public String generateFile(String fileName, String content) {
        try {
            // Ensure filename is safe
            String safeName = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
            if (safeName.isEmpty())
                safeName = "output.txt";

            Path downloadDir = Paths.get("web", "downloads");
            if (!Files.exists(downloadDir)) {
                Files.createDirectories(downloadDir);
            }

            Path filePath = downloadDir.resolve(safeName);
            Files.writeString(filePath, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

            return "I have created the file for you:\n\n" +
                    "[" + safeName + "](downloads/" + safeName + ")\n\n" +
                    "*(Click to view or right-click to save)*";
        } catch (IOException e) {
            e.printStackTrace();
            return "Error creating file: " + e.getMessage();
        }
    }
}
