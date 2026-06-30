package com.vishnu.code_review_assistant.service;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ReviewGenerationService {

    private static final Pattern JSON_BLOCK = Pattern.compile(
            "```(?:json)?\\s*\\n?(\\{[\\s\\S]*?\\})\\n?```", Pattern.MULTILINE);
    private static final Pattern JSON_OBJECT = Pattern.compile(
            "\\{[\\s\\S]*\\}", Pattern.DOTALL);

    private final ObjectMapper objectMapper;
    private final ObjectMapper lenientMapper;

    public ReviewGenerationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.lenientMapper = objectMapper.copy();
        this.lenientMapper.getFactory().enable(JsonParser.Feature.ALLOW_COMMENTS);
        this.lenientMapper.getFactory().enable(JsonParser.Feature.ALLOW_TRAILING_COMMA);
        this.lenientMapper.getFactory().enable(JsonParser.Feature.ALLOW_SINGLE_QUOTES);
        this.lenientMapper.getFactory().enable(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES);
        this.lenientMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.lenientMapper.configure(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY, true);
        this.lenientMapper.configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES, true);
    }

    public AIReviewOutput parseAndValidate(String rawResponse, String correlationId) {
        long startTime = System.currentTimeMillis();

        if (rawResponse == null || rawResponse.isBlank()) {
            log.warn("[{}] Empty AI response", correlationId);
            return AIReviewOutput.fallback("Empty response from AI model");
        }

        String json = extractJson(rawResponse);
        if (json == null) {
            log.warn("[{}] No JSON found in AI response - ResponseLength: {}, RawResponse:\n{}", correlationId, rawResponse.length(), rawResponse);
            return AIReviewOutput.fallback("Could not parse AI response as JSON");
        }

        try {
            String fixed = fixJson(json);
            AIReviewOutput review;

            log.info("[{}] Raw JSON extracted ({} chars): {}", correlationId, json.length(),
                json.substring(0, Math.min(500, json.length())));
            try {
                review = lenientMapper.readValue(fixed, AIReviewOutput.class);
            } catch (Exception e) {
                log.warn("[{}] Strict JSON parse failed: {}. Trying lenient extraction...", correlationId, e.getMessage());
                review = extractPartial(fixed, correlationId);
            }

            if (!review.isValid()) {
                log.warn("[{}] AI response missing required fields. Raw JSON ({} chars): {}",
                    correlationId, json.length(),
                    json.substring(0, Math.min(2000, json.length())));

                if (review.getIssues() != null && !review.getIssues().isEmpty()) {
                    log.info("[{}] Partial review with {} issues recovered", correlationId, review.getIssues().size());
                    if (review.getSummary() == null || review.getSummary().isBlank()) {
                        review.setSummary("AI review generated with partial data");
                    }
                    if (review.getOverallScore() == null) {
                        review.setOverallScore(5.0);
                    }
                    return review;
                }

                if (review.getOverallScore() != null && review.getOverallScore() > 0) {
                    log.info("[{}] Partial review recovered with score only (score={})", correlationId, review.getOverallScore());
                    if (review.getSummary() == null || review.getSummary().isBlank()) {
                        review.setSummary("AI review completed (summary not provided by model)");
                    }
                    return review;
                }

                return AIReviewOutput.fallback("AI response missing required fields (summary, overallScore). RAW[" +
                    json.substring(0, Math.min(1500, json.length())) + "]");
            }

            long duration = System.currentTimeMillis() - startTime;
            log.info("[{}] Review parsed - Issues: {}, Score: {}, Duration: {}ms",
                    correlationId,
                    review.hasIssues() ? review.getIssues().size() : 0,
                    review.getOverallScore(),
                    duration);
            return review;

        } catch (Exception e) {
            log.warn("[{}] Failed to process AI response: {}", correlationId, e.getMessage());
            String debugInfo = "RAW_JSON[" + json.substring(0, Math.min(1500, json.length())) + "]";
            return AIReviewOutput.fallback("Failed to parse: " + e.getMessage() + ". " + debugInfo);
        }
    }

    public AIReviewOutput parseRawResponse(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) return null;

        String json = extractJson(rawResponse);
        if (json == null) return null;

        try {
            return objectMapper.readValue(json, AIReviewOutput.class);
        } catch (JsonProcessingException e) {
            log.debug("Failed to parse raw AI response: {}", e.getMessage());
            return null;
        }
    }

    public String formatReviewComment(AIReviewOutput review, String correlationId) {
        StringBuilder sb = new StringBuilder();

        sb.append("## 🤖 AI Code Review\n\n");
        sb.append("**Overall Score:** ").append(formatScore(review.getOverallScore())).append("/10\n\n");

        sb.append(review.getSummary()).append("\n\n");

        if (review.hasIssues()) {
            sb.append("### Issues Found (").append(review.getIssues().size()).append(")\n\n");

            java.util.Map<String, java.util.List<AIReviewOutput.ReviewIssue>> bySeverity =
                    review.getIssues().stream()
                            .collect(Collectors.groupingBy(
                                    i -> i.getSeverity() != null ? i.getSeverity() : "info",
                                    java.util.LinkedHashMap::new,
                                    Collectors.toList()));

            for (var entry : bySeverity.entrySet()) {
                String severityLabel = entry.getKey().toUpperCase();
                String emoji = switch (entry.getKey().toLowerCase()) {
                    case "critical" -> "🔴";
                    case "major" -> "🟠";
                    case "minor" -> "🟡";
                    default -> "⚪";
                };
                sb.append(emoji).append(" **").append(severityLabel).append("**\n\n");

                for (AIReviewOutput.ReviewIssue issue : entry.getValue()) {
                    sb.append("- **").append(issue.getFile()).append("**");
                    if (issue.getLine() != null && issue.getLine() > 0) {
                        sb.append(":").append(issue.getLine());
                    }
                    sb.append(" — ").append(issue.getMessage()).append("\n");
                    if (issue.getSuggestion() != null && !issue.getSuggestion().isBlank()) {
                        sb.append("  - *Suggestion:* ").append(issue.getSuggestion()).append("\n");
                    }
                    sb.append("\n");
                }
            }
        }

        if (review.getStrengths() != null && !review.getStrengths().isEmpty()) {
            sb.append("### ✅ Strengths\n\n");
            for (String strength : review.getStrengths()) {
                sb.append("- ").append(strength).append("\n");
            }
            sb.append("\n");
        }

        if (review.getConcerns() != null && !review.getConcerns().isEmpty()) {
            sb.append("### ⚠️ Concerns\n\n");
            for (String concern : review.getConcerns()) {
                sb.append("- ").append(concern).append("\n");
            }
            sb.append("\n");
        }

        sb.append("---\n");
        sb.append("> 🤖 *This review was generated by AI Code Review Assistant using local inference.*\n");

        return sb.toString();
    }

    private AIReviewOutput extractPartial(String json, String correlationId) {
        AIReviewOutput review = new AIReviewOutput();
        try {
            com.fasterxml.jackson.databind.JsonNode root = lenientMapper.readTree(json);
            StringBuilder fieldLog = new StringBuilder();
            root.fieldNames().forEachRemaining(f -> fieldLog.append(f).append(", "));
            log.warn("[{}] JSON root fields: {}", correlationId, fieldLog);
            review.setSummary(extractText(root, "summary"));
            if (root.has("overallScore")) {
                review.setOverallScore(root.get("overallScore").asDouble());
            } else if (root.has("Overall Score")) {
                review.setOverallScore(root.get("Overall Score").asDouble());
            }
            review.setStrengths(extractStringList(root, "strengths"));
            review.setConcerns(extractStringList(root, "concerns"));
            if (root.has("issues") && root.get("issues").isArray()) {
                review.setIssues(extractIssues(root.get("issues")));
            }
            log.info("[{}] Partial extraction complete - summary={}, score={}, issues={}",
                    correlationId, review.getSummary(), review.getOverallScore(),
                    review.hasIssues() ? review.getIssues().size() : 0);
        } catch (Exception e) {
            log.warn("[{}] Lenient extraction failed: {}. Trying regex fallback...", correlationId, e.getMessage());
            review = extractByRegex(json);
        }
        if (review.getSummary() == null || review.getSummary().isBlank()) {
            log.warn("[{}] extractPartial result - summary=null, score={}, strengths={}, concerns={}, issues={}",
                correlationId, review.getOverallScore(),
                review.getStrengths() != null ? review.getStrengths().size() : 0,
                review.getConcerns() != null ? review.getConcerns().size() : 0,
                review.hasIssues() ? review.getIssues().size() : 0);
        }
        return review;
    }

    private String extractText(com.fasterxml.jackson.databind.JsonNode root, String field) {
        if (root.has(field)) {
            String val = root.get(field).asText();
            if (val != null && !val.isBlank()) return val;
        }
        if (root.has(capitalize(field))) {
            String val = root.get(capitalize(field)).asText();
            if (val != null && !val.isBlank()) return val;
        }
        return null;
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private AIReviewOutput extractByRegex(String json) {
        AIReviewOutput review = new AIReviewOutput();
        java.util.regex.Matcher m;

        m = java.util.regex.Pattern.compile("\"summary\"\\s*:\\s*\"([^\"]+)\"", java.util.regex.Pattern.DOTALL).matcher(json);
        if (m.find()) {
            String s = m.group(1).trim();
            if (!s.isEmpty()) review.setSummary(s);
        }
        if (review.getSummary() == null) {
            m = java.util.regex.Pattern.compile("\"Summary\"\\s*:\\s*\"([^\"]+)\"", java.util.regex.Pattern.DOTALL).matcher(json);
            if (m.find()) {
                String s = m.group(1).trim();
                if (!s.isEmpty()) review.setSummary(s);
            }
        }

        m = java.util.regex.Pattern.compile("\"overallScore\"\\s*:\\s*(\\d+\\.?\\d*)", java.util.regex.Pattern.DOTALL).matcher(json);
        if (m.find()) {
            try { review.setOverallScore(Double.parseDouble(m.group(1))); } catch (Exception ignored) {}
        }
        if (review.getOverallScore() == null) {
            m = java.util.regex.Pattern.compile("\"Overall Score\"\\s*:\\s*(\\d+\\.?\\d*)", java.util.regex.Pattern.DOTALL).matcher(json);
            if (m.find()) {
                try { review.setOverallScore(Double.parseDouble(m.group(1))); } catch (Exception ignored) {}
            }
        }

        return review;
    }

    private java.util.ArrayList<String> extractStringList(com.fasterxml.jackson.databind.JsonNode parent, String field) {
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        if (!parent.has(field)) return result;
        com.fasterxml.jackson.databind.JsonNode arr = parent.get(field);
        if (!arr.isArray()) {
            result.add(arr.asText());
            return result;
        }
        for (com.fasterxml.jackson.databind.JsonNode node : arr) {
            if (node.isTextual()) {
                result.add(node.asText());
            } else if (node.isObject()) {
                result.add(node.toString());
            } else {
                result.add(node.asText());
            }
        }
        return result;
    }

    private java.util.ArrayList<AIReviewOutput.ReviewIssue> extractIssues(com.fasterxml.jackson.databind.JsonNode arr) {
        java.util.ArrayList<AIReviewOutput.ReviewIssue> issues = new java.util.ArrayList<>();
        if (!arr.isArray()) return issues;
        for (com.fasterxml.jackson.databind.JsonNode node : arr) {
            if (!node.isObject()) continue;
            AIReviewOutput.ReviewIssue issue = new AIReviewOutput.ReviewIssue();
            if (node.has("severity")) issue.setSeverity(node.get("severity").asText());
            else if (node.has("Severity")) issue.setSeverity(node.get("Severity").asText());
            if (node.has("category")) issue.setCategory(node.get("category").asText());
            else if (node.has("Category")) issue.setCategory(node.get("Category").asText());
            if (node.has("file")) issue.setFile(node.get("file").asText());
            else if (node.has("File")) issue.setFile(node.get("File").asText());
            if (node.has("line")) issue.setLine(node.get("line").asInt());
            else if (node.has("Line")) issue.setLine(node.get("Line").asInt());
            if (node.has("message")) issue.setMessage(node.get("message").asText());
            else if (node.has("Message")) issue.setMessage(node.get("Message").asText());
            if (node.has("suggestion")) issue.setSuggestion(node.get("suggestion").asText());
            else if (node.has("Suggestion")) issue.setSuggestion(node.get("Suggestion").asText());
            if (node.has("confidence")) issue.setConfidence(node.get("confidence").asDouble());
            else if (node.has("Confidence")) issue.setConfidence(node.get("Confidence").asDouble());
            issues.add(issue);
        }
        return issues;
    }

    private String fixJson(String json) {
        if (json == null || json.isBlank()) return json;
        // Remove line comments (// and #) - more aggressive, works anywhere in line
        String fixed = json.replaceAll("(?m)//[^\\n]*", "");
        fixed = fixed.replaceAll("(?m)#[^\\n]*", "");
        // Remove block comments
        fixed = fixed.replaceAll("(?s)/\\*.*?\\*/", "");
        // Insert missing commas before next key on new line
        fixed = fixed.replaceAll("\"(\\s*)\\n(\\s*)(?=\")", "\",\n$2");
        fixed = fixed.replaceAll("(\\d)(\\s*)\\n(\\s*)(?=\")", "$1,\n$3");
        fixed = fixed.replaceAll("\\](\\s*)\\n(\\s*)(?=\")", "],\n$2");
        fixed = fixed.replaceAll("\\}(\\s*)\\n(\\s*)(?=\")", "},\n$2");
        // Close unclosed brackets (incomplete JSON)
        fixed = closeBrackets(fixed);
        if (!fixed.equals(json)) {
            log.debug("Fixed AI JSON response (comments/structure)");
        }
        return fixed;
    }

    private String closeBrackets(String json) {
        int openBraces = 0, openBrackets = 0;
        boolean inString = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"' && (i == 0 || json.charAt(i - 1) != '\\')) inString = !inString;
            if (inString) continue;
            if (c == '{') openBraces++;
            else if (c == '}') openBraces--;
            else if (c == '[') openBrackets++;
            else if (c == ']') openBrackets--;
        }
        StringBuilder sb = new StringBuilder(json.stripTrailing());
        while (openBrackets > 0) { sb.append(']'); openBrackets--; }
        while (openBraces > 0) { sb.append('}'); openBraces--; }
        return sb.toString();
    }

    private String extractJson(String rawResponse) {
        Matcher blockMatcher = JSON_BLOCK.matcher(rawResponse);
        if (blockMatcher.find()) {
            return blockMatcher.group(1).strip();
        }

        Matcher objectMatcher = JSON_OBJECT.matcher(rawResponse);
        if (objectMatcher.find()) {
            return objectMatcher.group().strip();
        }

        return null;
    }

    private String formatScore(Double score) {
        if (score == null) return "N/A";
        return String.format("%.1f", score);
    }
}
