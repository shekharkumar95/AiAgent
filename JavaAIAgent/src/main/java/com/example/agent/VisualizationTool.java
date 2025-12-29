package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class VisualizationTool {

    @Tool("Generates a visual chart or graph. " +
            "Arguments:\n" +
            " - style: The visual style (e.g. 'pie', 'bar', 'line').\n" +
            " - title: The chart title (e.g. 'Monthly Expenses').\n" +
            " - categories: Text labels (e.g. 'Rent, Food').\n" +
            " - values: Numeric values (e.g. '1000, 500').\n" +
            "Returns a markdown image link.")
    public String generateChart(String style, String title, String categories, String values) {
        System.out.println("[Agent] Request: Style='" + style + "', Title='" + title + "', Cats='" + categories
                + "', Vals='" + values + "'");

        // 1. Aggressive Type Detection
        // Scan ALL arguments for keywords to determine the intent
        String combinedForTypeCheck = (style != null ? style : "") + " " + (title != null ? title : "") + " "
                + (categories != null ? categories : "");
        combinedForTypeCheck = combinedForTypeCheck.toLowerCase();
        String type = "bar"; // Default

        if (combinedForTypeCheck.contains("pie") || combinedForTypeCheck.contains("circle"))
            type = "pie";
        else if (combinedForTypeCheck.contains("doughnut") || combinedForTypeCheck.contains("donut"))
            type = "doughnut";
        else if (combinedForTypeCheck.contains("line") || combinedForTypeCheck.contains("trend"))
            type = "line";
        else if (combinedForTypeCheck.contains("radar") || combinedForTypeCheck.contains("spider"))
            type = "radar";
        else if (combinedForTypeCheck.contains("bar") || combinedForTypeCheck.contains("column"))
            type = "bar";

        // 2. Smart Data Parsing
        // Heuristic: If values are missing OR look significantly fewer than categories
        // (e.g. 1 vs 3),
        // try to scrape numbers from the categories string.
        int approxCatCount = (categories != null) ? categories.split(",").length : 0;
        int approxValCount = (values != null) ? values.split("[,\\s]+").length : 0;

        boolean suspiciousData = (values == null || values.replaceAll("[^0-9]", "").isEmpty());
        if (!suspiciousData && approxValCount == 1 && approxCatCount > 1) {
            System.out.println("[Agent] Suspicious data detected (1 value vs " + approxCatCount
                    + " categories). Attempting repair...");
            suspiciousData = true;
        }

        if (suspiciousData) {
            System.out.println("[Agent] Attempting to extract data from categories string...");
            StringBuilder extractedLabels = new StringBuilder();
            StringBuilder extractedValues = new StringBuilder();

            String raw = (categories != null) ? categories : "";
            // Split by comma or newline to separate items
            String[] items = raw.split("[,\\n]+");

            int foundNumbers = 0;
            for (String item : items) {
                item = item.trim();
                // regex: find the distinct number part (e.g. "Rent 1000" -> "1000")
                // We look for a number at the end or beginning
                String number = item.replaceAll(".*?(\\d+(\\.\\d+)?).*", "$1");

                // If the entire item is just a number, that's fine too
                if (item.matches("^-?\\d+(\\.\\d+)?$")) {
                    number = item;
                }

                if (number.matches("-?\\d+(\\.\\d+)?") && !number.equals(item)) {
                    // We found a number EMBEDDED in text (e.g. "Rent 1000")
                    String text = item.replace(number, "").trim();
                    extractedLabels.append(text).append(",");
                    extractedValues.append(number).append(",");
                    foundNumbers++;
                } else if (items.length == 1 && approxValCount == 0) {
                    // Fallback: If only 1 item and no values, try to just parse it?
                    // Unlikely to help with the specific "Rent 1000, Food 500" case
                }
            }

            // Only overwrite if we found a reasonable amount of data (more than 0, and
            // preferably equal to items)
            if (foundNumbers > 0 && foundNumbers >= approxValCount) {
                if (extractedLabels.length() > 0) {
                    categories = extractedLabels.substring(0, extractedLabels.length() - 1);
                }
                if (extractedValues.length() > 0) {
                    values = extractedValues.substring(0, extractedValues.length() - 1);
                }
                System.out.println("[Agent] Repaired Data: Cats='" + categories + "', Vals='" + values + "'");
            }
        }

        // 3. Sanitize Title
        if (title == null || title.isEmpty() || title.length() < 2) {
            title = (style != null && style.length() > 3) ? style : "Chart";
        }
        String safeTitle = title.replace("\"", "\\\"");

        // 4. Process Lists
        String safeLabels = formatAsJsonArrayString(categories, true);
        String safeData = formatAsJsonArrayString(values, false);

        // 5. Construct Config
        String config = String.format(
                "{\"type\":\"%s\",\"data\":{\"labels\":%s,\"datasets\":[{\"label\":\"%s\",\"data\":%s}]}}",
                type, safeLabels, safeTitle, safeData);

        String encodedConfig = URLEncoder.encode(config, StandardCharsets.UTF_8);
        long timestamp = System.currentTimeMillis();
        String url = "https://quickchart.io/chart?c=" + encodedConfig + "&t=" + timestamp;

        return "I have created the " + type + " chart for you:\n\n" +
                "![Chart](" + url + ")\n\n" +
                "*(Chart generated via QuickChart.io)*";
    }

    private boolean isKnownType(String s) {
        if (s == null)
            return false;
        String t = s.toLowerCase().trim();
        return t.equals("pie") || t.equals("bar") || t.equals("line") || t.equals("doughnut") || t.equals("radar");
    }

    private String formatAsJsonArrayString(String input, boolean areStrings) {
        if (input == null)
            return "[]";
        input = input.trim();

        // If it looks like a JSON array, strip brackets to re-parse robustly
        if (input.startsWith("[") && input.endsWith("]")) {
            input = input.substring(1, input.length() - 1);
        }

        String[] parts;
        if (areStrings) {
            // Labels: split by comma only (labels may contain spaces)
            parts = input.split(",");
        } else {
            // Data: split by comma OR space (handles "1000 500 200")
            // Also sanitize: remove non-numeric chars except separators
            input = input.replaceAll("[^0-9,.\\s-]", "");
            parts = input.split("[,\\s]+");
        }

        StringBuilder sb = new StringBuilder();
        sb.append("[");

        boolean first = true;
        for (String part : parts) {
            String clean = part.trim();
            if (clean.isEmpty())
                continue; // Skip empty parts from split

            if (!first)
                sb.append(",");
            first = false;

            // Remove existing quotes if present
            clean = clean.replaceAll("^['\"]+|['\"]+$", "");

            if (areStrings) {
                // Wrap in double quotes and escape internal double quotes
                sb.append("\"").append(clean.replace("\"", "\\\"")).append("\"");
            } else {
                // Numbers: try to keep as number, default to 0
                sb.append(clean);
            }
        }
        sb.append("]");
        return sb.toString();
    }

    @Tool("Performs advanced calculations or data analysis on a set of numbers. " +
            "Returns a summary of the analysis (mean, median, sum, etc.)")
    public String analyzeData(String description, double[] numbers) {
        if (numbers == null || numbers.length == 0)
            return "No data provided for analysis.";

        double sum = 0;
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;

        for (double n : numbers) {
            sum += n;
            if (n < min)
                min = n;
            if (n > max)
                max = n;
        }

        double mean = sum / numbers.length;

        return String.format("Data Analysis for: %s\n- Count: %d\n- Sum: %.2f\n- Mean: %.2f\n- Min: %.2f\n- Max: %.2f",
                description, numbers.length, sum, mean, min, max);
    }
}
