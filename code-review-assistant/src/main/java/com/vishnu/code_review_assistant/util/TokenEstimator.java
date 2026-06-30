package com.vishnu.code_review_assistant.util;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TokenEstimator {

    private static final double DEFAULT_CHARS_PER_TOKEN = 4.0;

    private static final Map<String, Double> LANGUAGE_DENSITY = Map.ofEntries(
            Map.entry("Java", 3.8),
            Map.entry("Python", 3.5),
            Map.entry("JavaScript", 4.2),
            Map.entry("TypeScript", 4.0),
            Map.entry("Go", 3.6),
            Map.entry("Rust", 3.7),
            Map.entry("C++", 3.9),
            Map.entry("C", 3.9),
            Map.entry("Ruby", 3.4),
            Map.entry("PHP", 4.1),
            Map.entry("SQL", 3.0),
            Map.entry("YAML", 2.5),
            Map.entry("JSON", 2.8),
            Map.entry("HTML", 3.2),
            Map.entry("Markdown", 3.0)
    );

    public int estimate(String content, String language) {
        if (content == null || content.isEmpty()) return 0;
        double density = language != null
                ? LANGUAGE_DENSITY.getOrDefault(language, DEFAULT_CHARS_PER_TOKEN)
                : DEFAULT_CHARS_PER_TOKEN;
        return (int) Math.ceil(content.length() / density);
    }

    public int estimate(String content) {
        return estimate(content, null);
    }

    public int estimateLines(int lineCount, String language) {
        double avgCharsPerLine = getAverageCharsPerLine(language);
        return (int) Math.ceil((lineCount * avgCharsPerLine) / getDensity(language));
    }

    public int estimateWithOverhead(String content, String language, int overheadChars) {
        return estimate(content, language) + estimate(String.valueOf(new char[overheadChars]));
    }

    public double getDensity(String language) {
        return language != null
                ? LANGUAGE_DENSITY.getOrDefault(language, DEFAULT_CHARS_PER_TOKEN)
                : DEFAULT_CHARS_PER_TOKEN;
    }

    private double getAverageCharsPerLine(String language) {
        return switch (language != null ? language : "") {
            case "Java", "C++", "C", "C#" -> 45.0;
            case "Python", "Ruby" -> 35.0;
            case "JavaScript", "TypeScript" -> 40.0;
            case "Go" -> 38.0;
            case "Rust" -> 42.0;
            case "SQL" -> 50.0;
            case "YAML", "JSON" -> 30.0;
            case "Markdown" -> 50.0;
            default -> 40.0;
        };
    }
}
