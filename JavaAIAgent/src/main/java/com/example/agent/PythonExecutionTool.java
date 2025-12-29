package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.io.BufferedReader;

import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class PythonExecutionTool {

    @Tool("Executes a Python script for computations or data processing. " +
            "The code should be a complete, standalone Python script. " +
            "Returns the standard output (stdout) of the script.")
    public String executePythonCode(String pythonCode) {
        System.out.println("[Agent] Executing Python code...");

        try {
            // Create a temporary file for the script
            Path tempScript = Files.createTempFile("script", ".py");
            Files.write(tempScript, pythonCode.getBytes());

            // metadata check: is python available?
            // checking 'python' and 'python3'
            String pythonCmd = "python";
            if (!isCommandAvailable("python")) {
                if (isCommandAvailable("python3")) {
                    pythonCmd = "python3";
                } else {
                    return "Error: Python runtime not found on the system. I cannot execute the code, but here is the logic:\n\n```python\n"
                            + pythonCode + "\n```";
                }
            }

            ProcessBuilder pb = new ProcessBuilder(pythonCmd, tempScript.toAbsolutePath().toString());
            pb.redirectErrorStream(true); // Merge stderr into stdout

            Process process = pb.start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);

            if (!finished) {
                process.destroy();
                return "Error: Python script execution timed out (limit: 10s).";
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String output = reader.lines().collect(Collectors.joining("\n"));

                // Cleanup
                Files.deleteIfExists(tempScript);

                return "Python Execution Result:\n```\n" + output + "\n```";
            }

        } catch (Exception e) {
            return "Error executing Python script: " + e.getMessage();
        }
    }

    private boolean isCommandAvailable(String cmd) {
        try {
            Process p = new ProcessBuilder(cmd, "--version").start();
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
